"""케텐크라트(반궤도 차량) 모델·텍스처 생성기. PIL 없이 순수 파이썬.
소녀종말여행 케텐크라트(넨도로이드 모어·피규어 사진)를 참고: 모래색 차체, 앞 오토바이 바퀴와 포크·둥근 전조등,
가운데 운전석과 그릴 덮인 엔진 덮개, 뒤 짐칸(난간·말아 둔 담요), 궤도 위 양옆 수납함(회색 드럼),
뒤 받침대의 검은 드럼통 두 개, 엇갈린 큰 바퀴(구멍·살)가 보이는 궤도.

이 스크립트 하나가 모양과 텍스처를 모두 정한다:
  - src/.../client/HalftrackShape.java (상자 목록, 자동 생성 — 직접 고치지 말 것)
  - textures/entity/halftrack.png, textures/item/halftrack.png
사용: python tools/textures/make_halftrack.py [--preview 출력.png]
좌표는 엔티티 모델 픽셀(1/16블록), y는 아래로(땅 = 24), 앞이 -z, +x는 차의 왼쪽. 텍스처는 K배 해상도.
"""
import math, os, random, struct, sys, zlib

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "tiercity", "textures")
JAVA = os.path.join(ROOT, "src", "main", "java", "com", "example", "tiercity", "client", "HalftrackShape.java")
K = 2            # 모델 1픽셀 = 텍스처 K픽셀(모델은 K배로 만들고 렌더러가 1/K로 줄임)
TEX_W = 256

# ---------------------------------------------------------------- 모양
# 부품: 0 차체, 1~4 연료(남은 연료통 수만큼 보임: 뒤 드럼 2개, 왼쪽·오른쪽 수납함 드럼)
BOXES = []   # dict(part, mat, a=(x0,y0,z0), b=(x1,y1,z1), pivot, rot(도, x y z))


def box(a, b, mat, part=0, pivot=(0, 0, 0), rot=(0, 0, 0), **kw):
    """a, b: 피벗 기준 좌표(회전이 없으면 절대 좌표)."""
    BOXES.append(dict(part=part, mat=mat, a=a, b=b, pivot=pivot, rot=rot, **kw))


def mirror(a, b):
    return (-b[0], a[1], a[2]), (-a[0], b[1], b[2])


def both(a, b, mat, part=(0, 0), **kw):
    """왼쪽(+x)과 그 거울(-x) 둘 다. part는 (왼쪽, 오른쪽)."""
    box(a, b, mat, part[0], side=1, **kw)
    ma, mb = mirror(a, b)
    box(ma, mb, mat, part[1], side=-1, **kw)


def wheel(x0, x1, cz, cy, dia, mat):
    r = dia / 2
    both((x0, cy - r, cz - r), (x1, cy + r, cz + r), mat)


# 차체 (좌표는 모두 0.5 단위: 텍스처 K=2에서 면이 텍셀 경계에 맞음. 같은 평면에 겹치는 면이 없게 배치)
box((-6, 11, -10), (6, 18, 14), "hull", hull=True)                       # 몸통
box((-5, 13, -12.5), (5, 18, -10), "hull")                               # 앞 아래
box((-5.5, 0, -4.5), (5.5, 1, 0), "hull", pivot=(0, 11, -10), rot=(35, 0, 0))  # 앞 경사판
both((5, 8.5, -10), (6, 11, -2.5), "hull")                               # 운전석 옆벽
box((-5, 9, -10.5), (5, 11, -9.5), "dash")                               # 계기판 턱
box((-3.5, 9.5, -7.5), (3.5, 11, -3), "seat")                            # 운전석
box((-3.5, 6.5, -3.5), (3.5, 9.5, -2.5), "seat")                         # 등받이
box((-5, 8, -2.5), (5, 11, 6), "hull")                                   # 엔진 덮개 아래
box((-4.5, 6.5, -1.5), (4.5, 8, 6), "grille")                            # 엔진 덮개 위(그릴)
box((-4.5, 0, -2), (4.5, 0.5, 0), "hull", pivot=(0, 8, -1.5), rot=(40, 0, 0))   # 덮개 앞 경사
box((-0.5, 6, 4), (0.5, 6.5, 5), "steel")                                # 주유구
# 짐칸 난간·담요
both((5.5, 6.5, 6), (6, 7, 14), "rail")
both((5.5, 7, 6), (6, 11, 6.5), "rail")
both((5.5, 7, 14), (6, 11, 14.5), "rail")
both((5.5, 4.5, 13.5), (6, 6.5, 14), "rail")                             # 뒤 모서리 손잡이
box((-6, 6.5, 14), (6, 7, 14.5), "rail")
box((-5.5, 8.5, 11.5), (-0.5, 11, 13.5), "bedroll")
box((-5, 9, 11), (-1, 10.5, 14), "bedroll")
box((0.5, 8.5, 11.5), (5.5, 11, 13.5), "bedroll")
box((1, 9, 11), (5, 10.5, 14), "bedroll")
# 궤도 위 수납함
both((9.5, 10.5, -1), (10, 15, 14), "hull")
both((6, 11, -1), (9.5, 15, -0.5), "hull")
both((6, 11, 13.5), (9.5, 15, 14), "hull")
both((6, 14.5, -0.5), (9.5, 15, 13.5), "boxin")
box((7, 11.5, 1), (9, 14.5, 8.5), "drum_grey", part=3, axis="z")
box((-9, 11.5, 1), (-7, 14.5, 8.5), "drum_grey", part=4, axis="z")
both((7, 12.5, 9.5), (8.5, 14.5, 11), "canteen")
both((7, 13, 11.5), (8.5, 14.5, 13), "steel")
# 무한궤도: 위·아래 판 + 앞뒤 둥근 끝(5조각씩), 가운데는 비어 있어 바퀴가 그대로 보인다
TX0, TX1 = 6.5, 10
TR, TCY, TFZ, TBZ = 4.5, 19.5, -5, 10.5
both((TX0, 15, TFZ), (TX1, 16, TBZ), "tread", outer="u")
both((TX0, 23, TFZ), (TX1, 24, TBZ), "tread", outer="d")
for i in range(5):
    a = 18 + 36 * i
    # 조각은 바깥쪽에서 서로 닿지 않게 조금 짧게(마디 사이 홈처럼 보이고, 거의 같은 평면끼리 겹쳐 깜빡이지 않음)
    both((TX0, -TR, -1.25), (TX1, -TR + 1, 1.25), "tread", outer="u", pivot=(0, TCY, TFZ), rot=(a, 0, 0))
    both((TX0, -TR, -1.25), (TX1, -TR + 1, 1.25), "tread", outer="u", pivot=(0, TCY, TBZ), rot=(-a, 0, 0))
both((6.5, 16.5, -6), (7, 22.5, 12), "backing")                         # 바퀴 뒤 그늘(현가장치)
# 바퀴: 층마다 x를 띄워 겹치는 면이 없게(안쪽 살 바퀴 / 바깥 구멍 바퀴 / 맨 앞 기동륜·유동륜)
for cz in (-4, 3):
    wheel(7.5, 8, cz, TCY, 7, "wheel_spoke")
for cz in (-0.5, 6.5):
    wheel(8.5, 9.5, cz, TCY, 7, "wheel_holed")
    both((9.5, TCY - 0.75, cz - 0.75), (10, TCY + 0.75, cz + 0.75), "steel")   # 바퀴 축 머리
wheel(10, 10.5, TFZ, TCY, 6, "sprocket")                                # 축 머리(9.5~10)와 다른 층
wheel(10, 10.5, TBZ, TCY, 6, "wheel_spoke")
box((-5.5, 17.5, -9), (5.5, 18.5, 14.5), "steel")                        # 바닥판
# 앞 오토바이부
box((-1, 15, -24), (1, 24, -15), "front_tire")                           # 바퀴 살·테(옆면만 그림)
for i in range(12):                                                      # 타이어: 둥글게 12조각
    box((-1, -4.5, -1.25), (1, -3.5, 1.25), "tire", pivot=(0, 19.5, -19.5), rot=(15 + 30 * i, 0, 0))
for sx in (1.75, -1.75):
    box((-0.5, -11, -0.5), (0.5, 0, 0.5), "rail", pivot=(sx, 19.5, -19.5), rot=(-20, 0, 0))
box((-1.5, 8, -17), (1.5, 10.5, -14.5), "hull")                          # 핸들 머리
box((-1, 10, -15), (1, 12.5, -12.5), "hull")
box((-1.5, 8.5, -19.5), (1.5, 11.5, -17), "hull")                        # 전조등 몸통
box((-1, 9, -20), (1, 11, -19.5), "lamp")
for a in (-70, -35, 0, 35, 70):
    box((-1.5, -5.5, -1.5), (1.5, -5.0, 1.5), "hull", pivot=(0, 19.5, -19.5), rot=(a, 0, 0))   # 흙받이
box((-5, 7, -16), (5, 7.5, -15.5), "steel")                              # 핸들
both((4, 6.5, -16.5), (5.5, 8, -15), "grip")
box((-0.5, 7.5, -16), (0.5, 8, -15.5), "steel")
# 뒤 받침대·드럼
box((-5.5, 15, 14), (5.5, 15.5, 19), "steel")
both((5, 15.5, 14), (5.5, 16.5, 19), "steel")
box((-0.5, 16, 14), (0.5, 17, 16.5), "steel")                            # 견인 고리
for part, (x0, x1) in ((1, (0.5, 5.5)), (2, (-5.5, -0.5))):
    box((x0, 9, 15.5), (x1, 15, 19.5), "drum_black", part=part, axis="x")
    box((x0 + 0.5, 10, 15), (x1 - 0.5, 14, 20), "drum_black", part=part, axis="x")

# ---------------------------------------------------------------- 재질(3D 위치로 칠함)
SAND = (192, 170, 122)
rnd = random.Random(66)


def jit(c, f=0.06):
    k = 1 + (rnd.random() - 0.5) * 2 * f
    return tuple(max(0, min(255, int(v * k))) for v in c)


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def circle_tex(du, dv, kind):
    """원판 무늬(du, dv: 중심 기준 -1..1). None = 투명."""
    r = math.hypot(du, dv)
    ang = math.atan2(dv, du)
    if r > 1.0: return None
    if kind == "front_tire":
        if r > 0.77: return None                              # 타이어는 따로(둥근 조각)
        if r > 0.64: return mix(SAND, (90, 80, 60), 0.4)
        if r < 0.18: return (120, 106, 78)
        k = (ang * 8 / (2 * math.pi)) % 1
        return mix(SAND, (60, 54, 42), 0.3) if k < 0.22 else None
    if kind == "wheel_holed":
        if r > 0.86: return mix(SAND, (60, 52, 40), 0.35)
        if r < 0.2: return (110, 96, 70)
        if 0.38 < r < 0.68:
            k = (ang * 6 / (2 * math.pi)) % 1
            if 0.25 < k < 0.75 and abs(r - 0.53) < 0.12: return None
        return SAND if r > 0.25 else (150, 132, 96)
    if kind in ("wheel_spoke", "sprocket"):
        if kind == "sprocket" and r > 0.82:
            k = (ang * 10 / (2 * math.pi)) % 1
            return (70, 62, 48) if k < 0.5 else None
        if r > 0.8: return mix(SAND, (60, 52, 40), 0.3)
        if r < 0.22: return (120, 104, 76)
        k = (ang * 6 / (2 * math.pi)) % 1
        return mix(SAND, (40, 36, 30), 0.15) if k < 0.24 else None
    if kind == "lamp":
        if r > 0.85: return (80, 74, 60)
        return (236, 226, 180) if r > 0.3 else (255, 248, 214)
    return SAND


def paint(bx, face, lp, uv01):
    """bx: 상자, face: 'n s w e u d', lp: 상자 안 지역 좌표(x,y,z), uv01: 면 안 위치(0..1, 0..1)."""
    m = bx["mat"]
    x, y, z = lp
    a, b = bx["a"], bx["b"]
    edge = min(uv01[0], 1 - uv01[0], uv01[1], 1 - uv01[1])
    if m in ("hull", "boxin", "rail", "dash"):
        c = SAND if m != "boxin" else (150, 132, 94)
        if m == "rail": c = (176, 156, 112)
        if m == "dash" and face == "u" and abs(x) < 3: c = (40, 40, 40) if (int(x * K) % 3) else (200, 200, 190)
        c = jit(c, 0.05)
        if face in ("n", "s", "w", "e") and y > 15.5: c = mix(c, (96, 84, 64), min(1, (y - 15.5) / 3))   # 아래쪽 흙때
        if bx.get("hull") and face in ("w", "e") and -9 < z < -3 and 12 < y < 15:                  # "-+-" 표식
            zz, yy = (z + 9) * K, (y - 12) * K
            mark = (2 <= yy < 3 and (0 <= zz < 3 or 9 <= zz < 12)) or (3.5 <= zz < 4.5 and 0 <= yy < 5) or (yy >= 2 and yy < 3 and 2 <= zz < 7)
            if mark: c = (30, 30, 30)
        if bx.get("hull") and face == "u" and z > 6: c = mix(c, (120, 104, 76), 0.35)             # 짐칸 바닥
        if edge * min(b[0] - a[0], b[1] - a[1], b[2] - a[2], 99) < 0.0: pass
        return c if edge > 0.04 or m == "rail" else mix(c, (90, 78, 58), 0.45)
    if m == "grille":
        c = jit(SAND, 0.04)
        if face == "u" and abs(x) < 3.8 and 0 < z < 5.5 and int(z * K) % 2 == 0: c = (70, 62, 46)
        return c
    if m == "seat":
        return jit((64, 70, 64), 0.08)
    if m == "steel":
        return jit((74, 72, 66), 0.08)
    if m == "grip":
        return (28, 28, 28)
    if m == "canteen":
        return jit((110, 120, 104), 0.06)
    if m == "bedroll":
        c = (214, 200, 160)
        if abs(x - (a[0] + b[0]) / 2 - 1.2) < 0.35 or abs(x - (a[0] + b[0]) / 2 + 1.2) < 0.35: c = (96, 70, 46)   # 끈
        return jit(c, 0.05)
    if m in ("drum_black", "drum_grey"):
        base = (44, 46, 50) if m == "drum_black" else (130, 136, 138)
        ax = bx["axis"]
        t = x if ax == "x" else z
        lo, hi = (a[0], b[0]) if ax == "x" else (a[2], b[2])
        cap = (face in ("w", "e")) if ax == "x" else (face in ("n", "s"))
        if cap:
            r = 2 * max(abs(uv01[0] - 0.5), abs(uv01[1] - 0.5))
            return jit(mix(base, (0, 0, 0), 0.25) if r > 0.8 else base, 0.04)
        rel = (t - lo) / (hi - lo)
        rib = min(abs(rel - 1 / 3), abs(rel - 2 / 3)) * (hi - lo) < 0.35
        c = mix(base, (255, 255, 255), 0.12) if rib else base
        return jit(c, 0.05)
    if m == "tread":                                          # 궤도 판: 바깥면에 마디 홈, 나머지는 한 색(겹쳐도 티 안 나게)
        if face == bx["outer"]:
            return (66, 64, 60) if int(z * K) % 3 == 0 else (40, 40, 42)
        return (34, 34, 36)
    if m == "tire":
        return (36, 36, 38) if face == "u" and int(z * K) % 2 == 0 else (28, 28, 30)
    if m == "backing":
        return (30, 30, 30)
    if m == "track":
        dark, mid = (34, 34, 36), (58, 56, 54)
        if face in ("u", "d", "n", "s"):
            return mid if int((z if face in ("u", "d") else y) * K) % 3 == 0 else dark
        outer = (face == "e") == (bx.get("side", 1) > 0)
        if not outer: return (26, 26, 28)
        # 바깥면: 둥근 끝을 가진 고리(가운데는 투명 → 안쪽 바퀴가 보임)
        h = (b[1] - a[1]) / 2
        cy = (a[1] + b[1]) / 2
        zc = min(max(z, a[2] + h), b[2] - h)
        d = math.hypot(z - zc, y - cy)
        if d > h: return None
        if d > h - 1.0:
            return mid if int(z * K) % 3 == 0 else dark
        return None
    if m in ("wheel_holed", "wheel_spoke", "sprocket", "front_tire", "lamp"):
        if (m == "lamp" and face == "n") or (m != "lamp" and face in ("w", "e")):
            if m == "lamp":
                du, dv = (x - (a[0] + b[0]) / 2) / ((b[0] - a[0]) / 2), (y - (a[1] + b[1]) / 2) / ((b[1] - a[1]) / 2)
            else:
                du, dv = (z - (a[2] + b[2]) / 2) / ((b[2] - a[2]) / 2), (y - (a[1] + b[1]) / 2) / ((b[1] - a[1]) / 2)
            return circle_tex(du, dv, m)
        if m == "front_tire": return None                     # 네모난 테두리 없음
        if m == "lamp": return (90, 82, 64)
        return None                                           # 바퀴 테두리는 비움(원판처럼 보이게)
    return SAND


# ---------------------------------------------------------------- UV 배치·텍스처
def dims(bx):
    a, b = bx["a"], bx["b"]
    return [(b[i] - a[i]) * K for i in range(3)]


FACES = {  # 면: (사각형 위치 함수, 텍셀 → (지역 3D 좌표) 변환)
}


def face_rects(u, v, w, h, d):
    return {"u": (u + d, v, w, d), "d": (u + d + w, v, w, d), "w": (u, v + d, d, h),
            "n": (u + d, v + d, w, h), "e": (u + d + w, v + d, d, h), "s": (u + 2 * d + w, v + d, w, h)}


def texel_to_local(face, a, b, s, t):
    """면 안 위치(s 왼→오, t 위→아래, 0..1) → 지역 좌표. ModelPart.Cube의 UV 규칙과 같음."""
    x0, y0, z0 = a; x1, y1, z1 = b
    L = lambda p, q, k: p + (q - p) * k
    if face == "n": return (L(x0, x1, s), L(y0, y1, t), z0)
    if face == "s": return (L(x1, x0, s), L(y0, y1, t), z1)
    if face == "w": return (x0, L(y0, y1, t), L(z1, z0, s))
    if face == "e": return (x1, L(y0, y1, t), L(z0, z1, s))
    if face == "u": return (L(x0, x1, s), y0, L(z1, z0, t))
    if face == "d": return (L(x0, x1, s), y1, L(z1, z0, t))


def layout():
    u = v = row = 0
    order = sorted(range(len(BOXES)), key=lambda i: -(dims(BOXES[i])[2] + dims(BOXES[i])[1]))
    for i in order:
        w, h, d = [math.ceil(q) for q in dims(BOXES[i])]
        rw, rh = 2 * (w + d), d + h
        if u + rw > TEX_W:
            u, v, row = 0, v + row, 0
        BOXES[i]["uv"] = (u, v)
        u += rw
        row = max(row, rh)
    return v + row


def build_texture():
    H = layout()
    H = (H + 15) // 16 * 16
    px = [[(0, 0, 0, 0)] * TEX_W for _ in range(H)]
    for bx in BOXES:
        w, h, d = dims(bx)
        u, v = bx["uv"]
        for f, (fu, fv, fw, fh) in face_rects(u, v, w, h, d).items():
            iw, ih = int(round(fw)), int(round(fh))
            for j in range(ih):
                for i in range(iw):
                    s, t = (i + 0.5) / fw, (j + 0.5) / fh
                    lp = texel_to_local(f, bx["a"], bx["b"], s, t)
                    c = paint(bx, f, lp, (s, t))
                    X, Y = int(fu) + i, int(fv) + j
                    if c is not None and 0 <= X < TEX_W and 0 <= Y < H:
                        px[Y][X] = tuple(c[:3]) + (255,)
    return px, H


def write_png(path, w, h, px):
    raw = b"".join(b"\x00" + b"".join(bytes(px[y][x]) for x in range(w)) for y in range(h))
    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xffffffff)
    data = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
    data += chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(data)


def write_java(H):
    rows = []
    for bx in BOXES:
        a = [q * K for q in bx["a"]]
        w, h, d = dims(bx)
        p = [q * K for q in bx["pivot"]]
        r = [math.radians(q) for q in bx["rot"]]
        vals = [bx["part"], *bx["uv"], *a, w, h, d, *p, *r]
        rows.append("            {" + ", ".join(f"{q:g}F" if isinstance(q, float) else f"{q}F" for q in vals) + "},")
    src = f"""package com.example.tiercity.client;

/** 자동 생성: tools/textures/make_halftrack.py가 만든다. 직접 고치지 말 것. */
final class HalftrackShape {{
    private HalftrackShape() {{}}

    static final int TEX_W = {TEX_W}, TEX_H = {H};
    /** 모델은 K배 크기(텍스처 해상도), 렌더러가 1/K로 줄인다. */
    static final float K = {K}.0F;
    /** {{부품, u, v, x, y, z, 폭, 높이, 깊이, 피벗 x, y, z, 회전 x, y, z(라디안)}}. 부품 0 = 차체, 1~4 = 연료. */
    static final float[][] BOXES = {{
{chr(10).join(rows)}
    }};
}}
"""
    with open(JAVA, "w", encoding="utf-8", newline="\n") as f:
        f.write(src)


# ---------------------------------------------------------------- 미리보기(ModelPart와 같은 변환)
def rot_zyx(v, r):
    rx, ry, rz = r
    x, y, z = v
    # Rx
    y, z = y * math.cos(rx) - z * math.sin(rx), y * math.sin(rx) + z * math.cos(rx)
    # Ry
    x, z = x * math.cos(ry) + z * math.sin(ry), -x * math.sin(ry) + z * math.cos(ry)
    # Rz
    x, y = x * math.cos(rz) - y * math.sin(rz), x * math.sin(rz) + y * math.cos(rz)
    return (x, y, z)


def preview(path, tex, H, views=((35, 25), (145, 20), (90, 0), (0, 90))):
    S = 9
    CW, CH = 420, 300
    img = [[(214, 218, 222, 255)] * (CW * 2) for _ in range(CH * 2)]
    for vi, (yaw, pitch) in enumerate(views):
        ox, oy = (vi % 2) * CW, (vi // 2) * CH
        zb = [[-1e9] * CW for _ in range(CH)]
        cy_, sy_ = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
        cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))

        def proj(p):
            x, y, z = -p[0], -(p[1] - 16), p[2]                 # 렌더러: scale(-1,-1,1)
            x, z = x * cy_ - z * sy_, x * sy_ + z * cy_
            y, z = y * cp - z * sp, y * sp + z * cp
            return (CW / 2 + x * S, CH / 2 - y * S + 40, z)

        for bx in BOXES:
            if bx["part"] > 0 and False: continue
            w, h, d = dims(bx)
            u, v = bx["uv"]
            a, b = bx["a"], bx["b"]
            for f, (fu, fv, fw, fh) in face_rects(u, v, w, h, d).items():
                corners = [texel_to_local(f, a, b, s, t) for s, t in ((0, 0), (1, 0), (1, 1), (0, 1))]
                wc = []
                for c in corners:
                    r = rot_zyx(c, [math.radians(q) for q in bx["rot"]])
                    wc.append(proj(tuple(r[i] + bx["pivot"][i] for i in range(3))))
                shade = {"u": 1.0, "d": 0.5, "n": 0.8, "s": 0.8, "w": 0.65, "e": 0.65}[f]
                uvc = [(fu, fv), (fu + fw, fv), (fu + fw, fv + fh), (fu, fv + fh)]
                for tri in ((0, 1, 2), (0, 2, 3)):
                    P = [wc[i] for i in tri]; T = [uvc[i] for i in tri]
                    x0 = int(max(0, min(p[0] for p in P))); x1 = int(min(CW - 1, max(p[0] for p in P)) + 1)
                    y0 = int(max(0, min(p[1] for p in P))); y1 = int(min(CH - 1, max(p[1] for p in P)) + 1)
                    den = (P[1][1] - P[2][1]) * (P[0][0] - P[2][0]) + (P[2][0] - P[1][0]) * (P[0][1] - P[2][1])
                    if abs(den) < 1e-9: continue
                    for yy in range(y0, y1):
                        for xx in range(x0, x1):
                            l0 = ((P[1][1] - P[2][1]) * (xx - P[2][0]) + (P[2][0] - P[1][0]) * (yy - P[2][1])) / den
                            l1 = ((P[2][1] - P[0][1]) * (xx - P[2][0]) + (P[0][0] - P[2][0]) * (yy - P[2][1])) / den
                            l2 = 1 - l0 - l1
                            if min(l0, l1, l2) < -1e-6: continue
                            zz = l0 * P[0][2] + l1 * P[1][2] + l2 * P[2][2]
                            if zz <= zb[yy][xx]: continue
                            tu = l0 * T[0][0] + l1 * T[1][0] + l2 * T[2][0]
                            tv = l0 * T[0][1] + l1 * T[1][1] + l2 * T[2][1]
                            c = tex[min(H - 1, max(0, int(tv)))][min(TEX_W - 1, max(0, int(tu)))]
                            if c[3] == 0: continue
                            zb[yy][xx] = zz
                            img[oy + yy][ox + xx] = tuple(int(q * shade) for q in c[:3]) + (255,)
    write_png(path, CW * 2, CH * 2, img)


def item_icon():
    T = (0, 0, 0, 0)
    art = [
        "................",
        "................",
        "................",
        "..k.............",
        "..kk.....rrrr...",
        ".yss..sssssggs..",
        ".ss..ssssssssssb",
        ".ss.ssssssssssbb",
        "kks.sssssssssss.",
        "kwk.ddddddddddd.",
        "kwkdwdwdwdwdwdd.",
        ".k..ddddddddddd.",
        "................",
        "................",
        "................",
        "................",
    ]
    pal = {".": T, "k": (30, 30, 32, 255), "s": (192, 170, 122, 255), "g": (110, 98, 72, 255), "y": (240, 230, 180, 255),
           "r": (176, 156, 112, 255), "d": (40, 40, 42, 255), "w": (150, 132, 96, 255), "b": (44, 46, 50, 255)}
    px = [[pal[ch] for ch in r.ljust(16, ".")[:16]] for r in art]
    write_png(os.path.join(ASSETS, "item", "halftrack.png"), 16, 16, px)


if __name__ == "__main__":
    tex, H = build_texture()
    write_png(os.path.join(ASSETS, "entity", "halftrack.png"), TEX_W, H, tex)
    write_java(H)
    item_icon()
    if "--preview" in sys.argv:
        preview(sys.argv[sys.argv.index("--preview") + 1], tex, H)
    print("boxes", len(BOXES), "texture", TEX_W, "x", H)
