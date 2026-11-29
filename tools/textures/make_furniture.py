"""잠수함 가구 블록(2층 침대, 캐비닛, 탄약 상자, 식탁, 의자, 조종 패널)의 텍스처·블록 모델·블록 상태·아이템 모델,
개량어 엔티티 텍스처(32x32)와 아이템 그림(개량어, 구운 개량어, 개량어 양동이, 따뜻한 수프)을 만든다. PIL 없이 순수 파이썬.
사용: python tools/textures/make_furniture.py
"""
import json, os, random, struct, zlib

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "tiercity")
MOD = "tiercity:block/"


def write_png(path, w, h, px):
    raw = b"".join(b"\x00" + b"".join(bytes(px[y][x]) for x in range(w)) for y in range(h))

    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xffffffff)

    data = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
    data += chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(data)


def clamp(c):
    return tuple(max(0, min(255, int(v))) for v in c[:3]) + ((int(c[3]),) if len(c) > 3 else (255,))


class Img:
    def __init__(self, w, h, base=(0, 0, 0, 0), seed=1, noise=0):
        self.w, self.h = w, h
        r = random.Random(seed)
        self.px = [[clamp(tuple(v + r.uniform(-noise, noise) for v in base[:3]) + (base[3] if len(base) > 3 else 255,))
                    for _ in range(w)] for _ in range(h)]

    def put(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y][x] = clamp(c)

    def rect(self, x0, y0, x1, y1, c, noise=0, seed=1):
        r = random.Random(seed)
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.put(x, y, tuple(v + r.uniform(-noise, noise) for v in c[:3]) + ((c[3],) if len(c) > 3 else ()))

    def frame(self, x0, y0, x1, y1, c):
        for x in range(x0, x1 + 1):
            self.put(x, y0, c); self.put(x, y1, c)
        for y in range(y0, y1 + 1):
            self.put(x0, y, c); self.put(x1, y, c)

    def save(self, path):
        write_png(path, self.w, self.h, self.px)


def block_tex(name, img):
    img.save(os.path.join(ASSETS, "textures", "block", name + ".png"))


def item_tex(name, img):
    img.save(os.path.join(ASSETS, "textures", "item", name + ".png"))


# ---------------- 색 ----------------
PAINT = (104, 114, 98); PAINT_D = (70, 78, 66); PAINT_L = (134, 144, 126)
STEEL = (82, 86, 90); STEEL_D = (48, 51, 54); STEEL_L = (128, 132, 136)
CANVAS = (122, 128, 104); CANVAS_D = (92, 98, 78)
WOOD = (110, 112, 70); WOOD_D = (76, 78, 46)


def painted(seed, base=PAINT, rivets=True):
    t = Img(16, 16, base, seed, 5)
    r = random.Random(seed)
    for _ in range(7):                                   # 녹 자국
        x, y = r.randrange(16), r.randrange(16)
        t.put(x, y, (120, 84, 56)); t.put(x, min(15, y + 1), (104, 74, 50))
    if rivets:
        for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
            t.put(x, y, PAINT_L); t.put(x + 1 if x < 8 else x - 1, y + 1 if y < 8 else y - 1, PAINT_D)
    return t


def textures():
    block_tex("furn_paint", painted(11))
    t = Img(16, 16, STEEL, 12, 4)
    for y in range(0, 16, 4):
        t.rect(0, y, 15, y, STEEL_D)
    block_tex("furn_steel", t)
    t = Img(16, 16, CANVAS, 13, 6)                        # 매트리스: 누빈 줄
    for x in range(0, 16, 5):
        t.rect(x, 0, x, 15, CANVAS_D)
    t.rect(0, 0, 15, 0, CANVAS_D); t.rect(0, 15, 15, 15, CANVAS_D)
    block_tex("furn_mattress", t)
    t = Img(16, 16, (74, 82, 64), 14, 5)                  # 모포
    for y in (3, 9, 13):
        t.rect(0, y, 15, y, (60, 66, 52))
    block_tex("furn_blanket", t)
    block_tex("furn_pillow", Img(16, 16, (212, 210, 196), 15, 6))
    # 캐비닛 앞면: 문 둘, 가운데 이음새, 손잡이, 위 통풍 틈, 이름표
    t = painted(16)
    t.rect(7, 0, 8, 15, PAINT_D)
    t.frame(0, 0, 15, 15, PAINT_D)
    for y in (2, 4):
        t.rect(2, y, 5, y, STEEL_D); t.rect(10, y, 13, y, STEEL_D)
    t.rect(6, 7, 6, 10, STEEL_L); t.rect(9, 7, 9, 10, STEEL_L)
    t.rect(2, 11, 5, 12, (196, 190, 160)); t.rect(3, 11, 4, 11, (90, 90, 80))
    block_tex("cabinet_front", t)
    t = painted(17)
    t.frame(0, 0, 15, 15, PAINT_D)
    block_tex("cabinet_side", t)
    # 탄약 상자: 국방색 나무판, 쇠 모서리, 글씨 자리
    t = Img(16, 16, WOOD, 18, 6)
    for y in (4, 8, 12):
        t.rect(0, y, 15, y, WOOD_D)
    for x, y in ((0, 0), (14, 0), (0, 14), (14, 14)):
        t.rect(x, y, x + 1, y + 1, STEEL)
    t.rect(4, 5, 11, 7, (196, 186, 120)); t.rect(5, 6, 10, 6, (60, 60, 40))
    block_tex("crate_side", t)
    t = Img(16, 16, WOOD, 19, 6)
    for x in (5, 10):
        t.rect(x, 0, x, 15, WOOD_D)
    t.rect(0, 7, 15, 8, STEEL_D)
    block_tex("crate_top", t)
    # 식탁 윗면(회색 리놀륨), 의자 방석
    t = Img(16, 16, (150, 150, 142), 20, 4)
    t.frame(0, 0, 15, 15, (110, 110, 104))
    block_tex("table_top", t)
    block_tex("chair_seat", Img(16, 16, (92, 58, 48), 21, 6))
    # 조종 패널: 어두운 판에 계기·버튼·작은 화면
    t = Img(16, 16, (46, 50, 52), 22, 3)
    t.frame(0, 0, 15, 15, (30, 32, 34))
    for cx, cy in ((3, 4), (8, 4), (13, 4)):             # 둥근 계기
        for dx in range(-2, 3):
            for dy in range(-2, 3):
                if dx * dx + dy * dy <= 5:
                    t.put(cx + dx, cy + dy, (220, 214, 190))
        t.put(cx, cy, (30, 30, 30)); t.put(cx + 1, cy - 1, (180, 40, 30))
    t.rect(2, 9, 6, 12, (40, 120, 80)); t.rect(3, 10, 5, 10, (120, 230, 160))   # 녹색 화면
    for i, c in enumerate(((200, 40, 30), (220, 180, 40), (60, 170, 60), (220, 220, 210))):
        t.rect(9 + i * 1 + i, 10, 9 + i * 2, 11, c)
    block_tex("console_panel", t)
    t = Img(16, 16, (46, 50, 52), 23, 3)
    for x in range(2, 14, 3):
        t.rect(x, 3, x + 1, 3, (90, 200, 120)); t.rect(x, 6, x + 1, 6, (220, 170, 50))
    t.rect(1, 9, 14, 13, (24, 26, 28))
    for x in range(2, 14, 2):
        t.put(x, 11, (110, 200, 220))
    block_tex("console_board", t)


# ---------------- 모델 ----------------
def face(t, uv):
    return {"texture": t, "uv": uv}


def box(frm, to, tex, faces=None):
    fs = {}
    for d in ("north", "south", "east", "west", "up", "down"):
        t = (faces or {}).get(d, tex)
        if t is None:
            continue
        if d in ("up", "down"):
            uv = [frm[0], frm[2], to[0], to[2]]
        elif d in ("north", "south"):
            uv = [frm[0], max(0, 16 - to[1]), to[0], max(0, 16 - frm[1])]
        else:
            uv = [frm[2], max(0, 16 - to[1]), to[2], max(0, 16 - frm[1])]
        uv = [min(16, max(0, v)) for v in uv]
        fs[d] = face(t, uv)
    return {"from": frm, "to": to, "faces": fs}


def model(name, textures, elements):
    t = dict(textures)
    t.setdefault("particle", next(iter(textures.values())))
    data = {"parent": "minecraft:block/block", "textures": t, "elements": elements}
    path = os.path.join(ASSETS, "models", "block", name + ".json")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, indent=1)


def facing_state(name, models_by_extra=None):
    rots = {"north": 0, "east": 90, "south": 180, "west": 270}
    v = {}
    if models_by_extra:
        for extra, m in models_by_extra.items():
            for d, r in rots.items():
                v["facing=%s,%s" % (d, extra)] = {"model": MOD + m, "y": r} if r else {"model": MOD + m}
    else:
        for d, r in rots.items():
            v["facing=" + d] = {"model": MOD + name, "y": r} if r else {"model": MOD + name}
    with open(os.path.join(ASSETS, "blockstates", name + ".json"), "w", encoding="utf-8") as f:
        json.dump({"variants": v}, f, indent=1)


def item_model(name, parent):
    with open(os.path.join(ASSETS, "models", "item", name + ".json"), "w", encoding="utf-8") as f:
        json.dump({"parent": parent}, f, indent=1)


def models():
    P, S, M, B, W = "#p", "#s", "#m", "#b", "#w"
    tx = {"p": MOD + "furn_paint", "s": MOD + "furn_steel", "m": MOD + "furn_mattress", "b": MOD + "furn_blanket", "w": MOD + "furn_pillow"}
    # 2층 침대(정면 = 북쪽이 통로 쪽, 남쪽은 벽판). 길게 이어 놓으면 긴 침대가 된다
    model("bunk_bed_lower", tx, [
        box([0, 0, 14.5], [16, 16, 16], P),                       # 벽판
        box([0, 3, 1], [16, 5, 14.5], S),                         # 침대 틀
        box([0, 5, 1.5], [16, 7.5, 14.5], M),                     # 매트리스
        box([10, 7.5, 2], [15, 8.5, 14], B),                      # 접은 모포
        box([1, 7.5, 9.5], [5, 9, 14], W),                        # 베개
        box([0, 4.5, 0.5], [16, 6, 1.5], S),                      # 앞 테두리
        box([0, 0, 1], [1, 3, 2], S), box([15, 0, 1], [16, 3, 2], S),
    ])
    model("bunk_bed_upper", tx, [
        box([0, 0, 14.5], [16, 12, 16], P),
        box([0, 3, 1], [16, 5, 14.5], S),
        box([0, 5, 1.5], [16, 7.5, 14.5], M),
        box([2, 7.5, 2], [8, 8.5, 14], B),
        box([11, 7.5, 9.5], [15, 9, 14], W),
        box([0, 8, 0.5], [16, 9, 1.5], S),                        # 떨어지지 않게 난간
        box([0, 3, 0.5], [1, 9, 1.5], S), box([15, 3, 0.5], [16, 9, 1.5], S),
        box([0.5, 9, 0.75], [1.5, 16, 1.75], S),                  # 천장에 매단 막대
    ])
    with open(os.path.join(ASSETS, "blockstates", "bunk_bed.json"), "w", encoding="utf-8") as f:
        rots = {"north": 0, "east": 90, "south": 180, "west": 270}
        v = {}
        for d, r in rots.items():
            for h in ("lower", "upper"):
                e = {"model": MOD + "bunk_bed_" + h}
                if r:
                    e["y"] = r
                v["facing=%s,half=%s" % (d, h)] = e
        json.dump({"variants": v}, f, indent=1)
    # 캐비닛
    model("cabinet", {"f": MOD + "cabinet_front", "s": MOD + "cabinet_side", "t": MOD + "furn_steel"}, [
        box([1, 0, 2.5], [15, 15, 16], "#s", {"north": "#f", "up": "#t", "down": "#t"}),
        box([0.5, 15, 2], [15.5, 16, 16], "#t"),
        box([6.2, 6, 1.8], [6.9, 10, 2.5], "#t"), box([9.1, 6, 1.8], [9.8, 10, 2.5], "#t"),
    ])
    # 탄약 상자
    model("ammo_crate", {"s": MOD + "crate_side", "t": MOD + "crate_top", "m": MOD + "furn_steel"}, [
        box([1, 0, 2], [15, 9, 14], "#s", {"up": "#t", "down": "#t"}),
        box([0.5, 9, 1.5], [15.5, 10, 14.5], "#t", {"north": "#m", "south": "#m", "east": "#m", "west": "#m"}),
        box([3, 4, 1.4], [5, 5.5, 2], "#m"), box([11, 4, 1.4], [13, 5.5, 2], "#m"),
    ])
    # 식탁(바닥에 볼트로 고정한 기둥 하나)
    model("mess_table", {"t": MOD + "table_top", "s": MOD + "furn_steel"}, [
        box([0, 13, 0], [16, 15, 16], "#s", {"up": "#t"}),
        box([6, 1, 6], [10, 13, 10], "#s"),
        box([3, 0, 3], [13, 1, 13], "#s"),
    ])
    # 의자(정면 = 앉은 사람이 보는 쪽, 등받이는 남쪽)
    model("chair", {"s": MOD + "furn_steel", "c": MOD + "chair_seat"}, [
        box([3, 0, 3], [4.5, 8, 4.5], "#s"), box([11.5, 0, 3], [13, 8, 4.5], "#s"),
        box([3, 0, 11.5], [4.5, 8, 13], "#s"), box([11.5, 0, 11.5], [13, 8, 13], "#s"),
        box([3, 8, 3], [13, 10, 13], "#c", {"down": "#s"}),
        box([3.5, 10, 11.5], [12.5, 17, 13], "#c", {"south": "#s"}),
    ])
    # 조종 패널: 아래 몸통, 계단식으로 기운 계기판, 뒤쪽 세운 표시판
    model("console", {"p": MOD + "console_panel", "b": MOD + "console_board", "s": MOD + "furn_paint"}, [
        box([0, 0, 4], [16, 10, 16], "#s"),
        box([0, 10, 4], [16, 11, 8], "#s", {"up": "#p"}),
        box([0, 11, 8], [16, 12, 12], "#s", {"up": "#p"}),
        box([0, 10, 12], [16, 16, 16], "#s", {"north": "#b"}),
    ])
    for n in ("cabinet", "ammo_crate", "mess_table", "chair", "console"):
        facing_state(n)
        item_model(n, MOD + n)
    item_model("bunk_bed", MOD + "bunk_bed_lower")


# ---------------- 개량어 ----------------
def fish_texture():
    """ModelPart 상자 UV(u, v, w, h, d): 위 [u+d, u+d+w]x[v, v+d], 아래 [u+d+w, u+d+2w], 서(-x) [u, u+d]x[v+d, v+d+h](왼쪽 열 = 뒤),
    북(-z, 앞) [u+d, u+d+w], 동(+x) [u+d+w, u+2d+w](왼쪽 열 = 앞), 남(+z, 뒤) [u+2d+w, u+2d+2w]."""
    t = Img(32, 32, (0, 0, 0, 0))
    BACK = (58, 82, 98); SIDE = (150, 166, 172); BELLY = (214, 216, 204); LINE = (196, 168, 96); SPOT = (88, 110, 122)
    FIN = (112, 140, 156, 220); FIN_D = (78, 102, 118, 230)

    def side(x0, y0, w, h, seed, eye=None, front_left=True):
        r = random.Random(seed)
        for y in range(h):
            f = y / max(1, h - 1)
            c = BACK if f < 0.3 else (SIDE if f < 0.75 else BELLY)
            for x in range(w):
                cc = tuple(v + r.uniform(-6, 6) for v in c)
                if f >= 0.3 and f < 0.5 and r.random() < 0.25:
                    cc = SPOT
                t.put(x0 + x, y0 + y, cc)
        if h >= 5:
            for x in range(w):
                t.put(x0 + x, y0 + h // 2, LINE)                 # 옆줄(노르스름)
        if eye is not None:
            ex = x0 + (eye if front_left else w - 1 - eye)
            t.put(ex, y0 + 1, (20, 20, 22)); t.put(ex, y0 + 2, (232, 222, 170))

    # 몸통 (0,0) w3 h5 d7
    u, v, w, h, d = 0, 0, 3, 5, 7
    t.rect(u + d, v, u + d + w - 1, v + d - 1, BACK, 6, 1)
    t.rect(u + d + w, v, u + d + 2 * w - 1, v + d - 1, BELLY, 6, 2)
    side(u, v + d, d, h, 3)
    side(u + d + w, v + d, d, h, 4)
    t.rect(u + d, v + d, u + d + w - 1, v + d + h - 1, SIDE, 6, 5)
    t.rect(u + 2 * d + w, v + d, u + 2 * d + 2 * w - 1, v + d + h - 1, SIDE, 6, 6)
    # 머리 (0,12) w3 h4 d3: 큰 눈(양옆 앞쪽), 앞은 입
    u, v, w, h, d = 0, 12, 3, 4, 3
    t.rect(u + d, v, u + d + w - 1, v + d - 1, BACK, 6, 7)
    t.rect(u + d + w, v, u + d + 2 * w - 1, v + d - 1, BELLY, 6, 8)
    side(u, v + d, d, h, 9, eye=0, front_left=False)
    side(u + d + w, v + d, d, h, 10, eye=0, front_left=True)
    t.rect(u + d, v + d, u + d + w - 1, v + d + h - 1, SIDE, 6, 11)
    t.rect(u + d, v + d + 2, u + d + w - 1, v + d + 2, (60, 50, 50))  # 입
    t.rect(u + 2 * d + w, v + d, u + 2 * d + 2 * w - 1, v + d + h - 1, SIDE, 6, 12)

    def fin(u, v, w, h, d, fork=False):
        # 두께 0 지느러미: 서·동 면만 보임(d x h)
        for x0 in (u, u + d + w):
            for y in range(h):
                for x in range(d):
                    xx = x if x0 == u else d - 1 - x                # 뒤로 갈수록 x 큼(앞 = 0)
                    if fork and xx >= d - 2 and abs(y - (h - 1) / 2) < 1.0:
                        continue                                    # 갈라진 꼬리
                    c = FIN_D if (y + xx) % 2 == 0 and xx > 0 else FIN
                    t.put(x0 + x, v + d + y, c)

    fin(20, 0, 0, 5, 5, fork=True)
    fin(20, 10, 0, 2, 4)
    fin(12, 16, 0, 1, 2)
    for u, v in ((12, 12), (12, 14)):                              # 가슴지느러미(w2 h0 d2): 위·아래 면
        t.rect(u + 2, v, u + 5, v + 1, FIN)
    t.save(os.path.join(ASSETS, "textures", "entity", "improved_fish.png"))


def fish_icon(cooked):
    t = Img(16, 16, (0, 0, 0, 0))
    body = (150, 166, 172) if not cooked else (176, 112, 60)
    back = (58, 82, 98) if not cooked else (120, 70, 36)
    belly = (214, 216, 204) if not cooked else (214, 168, 110)
    for x in range(2, 12):                                         # 몸통(타원)
        hh = int(3.2 * (1 - ((x - 6.5) / 5.6) ** 2) ** 0.5) + 1
        for y in range(8 - hh, 8 + hh + 1):
            c = back if y < 8 - hh // 2 else (belly if y > 8 + hh // 2 else body)
            t.put(x, y, c)
    for y in range(4, 13):                                         # 꼬리
        if abs(y - 8) >= 1:
            t.put(13 + (abs(y - 8) > 2), y, (112, 140, 156) if not cooked else (150, 90, 44))
    t.rect(12, 6, 12, 10, (112, 140, 156) if not cooked else (150, 90, 44))
    if not cooked:
        t.rect(3, 6, 3, 6, (20, 20, 22)); t.put(4, 6, (232, 222, 170))
        for x in range(4, 11):
            t.put(x, 8, (196, 168, 96))
    else:
        for x in range(4, 11, 3):
            t.rect(x, 6, x, 10, (90, 50, 26))                     # 구운 줄
    return t


def bucket_icon():
    t = Img(16, 16, (0, 0, 0, 0))
    IRON = (190, 192, 196); IRON_D = (120, 122, 128)
    for y in range(6, 15):
        x0, x1 = 3 + (y - 6) // 4, 12 - (y - 6) // 4
        for x in range(x0, x1 + 1):
            t.put(x, y, IRON_D if x in (x0, x1) or y == 14 else IRON)
    t.rect(3, 6, 12, 7, (60, 100, 170))                             # 물
    t.rect(6, 6, 9, 6, (150, 166, 172)); t.put(6, 6, (20, 20, 22))   # 물고기 등
    for x in range(4, 12):                                         # 손잡이
        t.put(x, 3 if 5 <= x <= 10 else 4, IRON_D)
    t.put(3, 5, IRON_D); t.put(12, 5, IRON_D)
    return t


def soup_icon():
    t = Img(16, 16, (0, 0, 0, 0))
    BOWL = (120, 82, 50); BOWL_D = (86, 56, 32); SOUP = (210, 150, 80); SOUP_L = (236, 190, 120)
    for y in range(8, 14):
        x0, x1 = 2 + (y - 8) // 2, 13 - (y - 8) // 2
        for x in range(x0, x1 + 1):
            t.put(x, y, BOWL_D if y == 13 or x in (x0, x1) else BOWL)
    t.rect(2, 7, 13, 8, SOUP)
    for x, y in ((4, 7), (8, 7), (11, 8)):
        t.put(x, y, SOUP_L)
    t.put(6, 8, (120, 140, 70)); t.put(10, 7, (150, 90, 50))       # 건더기
    for x in (5, 8, 11):                                           # 김
        t.put(x, 5, (230, 230, 230, 150)); t.put(x - 1, 4, (230, 230, 230, 110)); t.put(x, 3, (230, 230, 230, 80))
    return t


if __name__ == "__main__":
    textures()
    models()
    fish_texture()
    item_tex("improved_fish", fish_icon(False))
    item_tex("cooked_improved_fish", fish_icon(True))
    item_tex("improved_fish_bucket", bucket_icon())
    item_tex("warm_soup", soup_icon())
    print("ok")
