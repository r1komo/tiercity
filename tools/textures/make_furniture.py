"""잠수함 가구 블록(2층 침대, 캐비닛, 탄약 상자, 식탁, 의자, 조종 패널)의 텍스처·블록 모델·블록 상태·아이템 모델,
Fih(개량어) 엔티티 텍스처(32x32)와 아이템 그림(Fih, 구운 Fih, Fih 양동이, 따뜻한 수프)을 만든다. PIL 없이 순수 파이썬.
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
    """Fih(개량어): 크림색 통통한 방추형 물고기, 작은 검은 눈, 아가미 줄 셋, 갈라진 꼬리.
    ModelPart 상자 UV(u, v, w, h, d): 위 [u+d, u+d+w]x[v, v+d], 아래 [u+d+w, u+d+2w], 서(-x) [u, u+d]x[v+d, v+d+h](왼쪽 열 = 뒤),
    북(-z, 앞) [u+d, u+d+w], 동(+x) [u+d+w, u+2d+w](왼쪽 열 = 앞), 남(+z, 뒤) [u+2d+w, u+2d+2w]."""
    t = Img(32, 32, (0, 0, 0, 0))
    TOP = (246, 238, 222); MID = (236, 226, 204); LOW = (218, 206, 182); LINE = (190, 170, 142); EYE = (24, 22, 22)

    def shade(y, h):
        f = y / max(1, h - 1)
        return TOP if f < 0.25 else (MID if f < 0.75 else LOW)

    def cube(u, v, w, h, d, seed):
        r = random.Random(seed)
        n = lambda c: tuple(x + r.uniform(-4, 4) for x in c)
        for x in range(w):                                   # 위·아래
            for z in range(d):
                t.put(u + d + x, v + z, n(TOP))
                t.put(u + d + w + x, v + z, n(LOW))
        for y in range(h):                                   # 옆·앞·뒤
            c = shade(y, h)
            for z in range(d):
                t.put(u + z, v + d + y, n(c))
                t.put(u + d + w + z, v + d + y, n(c))
            for x in range(w):
                t.put(u + d + x, v + d + y, n(c))
                t.put(u + 2 * d + w + x, v + d + y, n(c))

    cube(0, 0, 4, 4, 6, 1)        # 몸통
    cube(0, 10, 3, 3, 3, 2)       # 머리
    cube(12, 10, 2, 2, 1, 3)      # 주둥이
    cube(0, 16, 3, 3, 3, 4)       # 꼬리 쪽 몸통
    cube(12, 16, 1, 2, 2, 5)      # 꼬리자루
    # 머리 양옆 눈(앞쪽, 위에서 둘째 줄)
    u, v, w, h, d = 0, 10, 3, 3, 3
    t.put(u + d - 1, v + d + 1, EYE)                         # 서쪽 면: 오른쪽 열이 앞
    t.put(u + d + w, v + d + 1, EYE)                         # 동쪽 면: 왼쪽 열이 앞
    # 몸통 앞쪽 아가미 줄 셋(옆면 앞쪽 열들)
    u, v, w, h, d = 0, 0, 4, 4, 6
    for i in range(3):
        for y in range(1, 4):
            t.put(u + d - 1 - i, v + d + y, LINE)            # 서쪽(앞 = 오른쪽)
            t.put(u + d + w + i, v + d + y, LINE)            # 동쪽(앞 = 왼쪽)
    # 주둥이 앞 입
    u, v, w, h, d = 12, 10, 2, 2, 1
    t.put(u + d, v + d + 1, (150, 120, 100)); t.put(u + d + 1, v + d + 1, (150, 120, 100))
    # 꼬리지느러미(두께 0, 서·동 면 d3 x h6): 갈라진 V, 가장자리 살짝 진하게
    u, v, w, h, d = 20, 0, 0, 6, 3
    for x0, front_left in ((u, False), (u + d + w, True)):
        for y in range(h):
            for z in range(d):
                back = z if front_left else d - 1 - z            # 0 = 꼬리자루 쪽
                mid = abs(y - (h - 1) / 2)
                if back >= 1 and mid < 1.0:
                    continue                                     # 가운데 홈
                if back == 2 and mid < 2.0:
                    continue
                c = LINE if (back == 2 or mid >= 2.5) else MID
                t.put(x0 + z, v + d + y, c)
    t.save(os.path.join(ASSETS, "textures", "entity", "improved_fish.png"))


FISH_ART = [
    "................",
    "...........t..t.",
    "...........tt.t.",
    "............ttt.",
    "...........wmd..",
    "........wwwwmd..",
    "......wwwwwmmd..",
    ".....wwwwwmmmd..",
    "....wwwwwmmmd...",
    "...wwwlwmmmdd...",
    "..wwwlwlmmdd....",
    ".wewlwlmmmdd....",
    ".wwmmlmmmdd.....",
    "..dmmmmddd......",
    "...ddddd........",
    "................",
]


def fish_icon(cooked):
    """비스듬히 누운 통통한 물고기(머리 왼쪽 아래, 꼬리 오른쪽 위). 구운 것은 노릇한 색과 석쇠 자국."""
    t = Img(16, 16, (0, 0, 0, 0))
    if cooked:
        pal = {"w": (218, 156, 84), "m": (196, 128, 62), "d": (150, 90, 40), "l": (104, 58, 26), "e": (196, 128, 62), "t": (170, 104, 48)}
    else:
        pal = {"w": (248, 242, 228), "m": (234, 224, 200), "d": (200, 186, 160), "l": (176, 156, 128), "e": (22, 20, 20), "t": (222, 210, 186)}
    for y, row in enumerate(FISH_ART):
        for x, ch in enumerate(row):
            if ch in pal:
                t.put(x, y, pal[ch])
    return t


def bucket_icon():
    t = Img(16, 16, (0, 0, 0, 0))
    IRON = (190, 192, 196); IRON_D = (120, 122, 128)
    for y in range(6, 15):
        x0, x1 = 3 + (y - 6) // 4, 12 - (y - 6) // 4
        for x in range(x0, x1 + 1):
            t.put(x, y, IRON_D if x in (x0, x1) or y == 14 else IRON)
    t.rect(3, 6, 12, 7, (60, 100, 170))                             # 물
    t.rect(6, 6, 9, 6, (236, 226, 204)); t.put(6, 6, (20, 20, 22))   # 물고기 등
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


# ---------------- 박물관 화석 ----------------
BONE = (226, 214, 184); BONE_D = (188, 170, 136); BONE_L = (240, 232, 210)


def fossil_textures():
    t = Img(16, 16, BONE, 31, 7)
    r = random.Random(32)
    for _ in range(6):                                   # 금
        x, y = r.randrange(16), r.randrange(16)
        for k in range(r.randrange(2, 5)):
            t.put(x + k, y + (k // 2), BONE_D)
    for _ in range(10):
        t.put(r.randrange(16), r.randrange(16), BONE_L)
    block_tex("fossil_bone", t)
    t = Img(16, 16, (150, 130, 100), 33, 6)              # 머리뼈 눈구멍·콧구멍 쪽(어둡게)
    block_tex("fossil_dark", t)
    # 화석 판: 사암 판에 박힌 암모나이트 나선과 작은 물고기 뼈
    t = Img(16, 16, (196, 178, 140), 34, 6)
    t.frame(0, 0, 15, 15, (150, 132, 100))
    import math
    for k in range(120):
        a = k * 0.18
        rr = 0.35 * a
        x, y = 6 + rr * math.cos(a), 7 + rr * math.sin(a)
        if rr < 5.2:
            t.put(int(x), int(y), BONE_D if k % 6 else (120, 100, 74))
    for x in range(9, 15):
        t.put(x, 12, (120, 100, 74))
        if x % 2 == 0:
            t.put(x, 11, BONE_D); t.put(x, 13, BONE_D)
    t.put(14, 11, (120, 100, 74)); t.put(14, 13, (120, 100, 74))
    block_tex("fossil_plate", t)


def axis_state(name, along_z):
    """기본 모델이 z(along_z) 또는 y 방향일 때 축별 회전."""
    if along_z:
        v = {"axis=z": {"model": MOD + name}, "axis=x": {"model": MOD + name, "y": 90}, "axis=y": {"model": MOD + name, "x": 90}}
    else:
        v = {"axis=y": {"model": MOD + name}, "axis=z": {"model": MOD + name, "x": 90}, "axis=x": {"model": MOD + name, "x": 90, "y": 90}}
    with open(os.path.join(ASSETS, "blockstates", name + ".json"), "w", encoding="utf-8") as f:
        json.dump({"variants": v}, f, indent=1)


def fossil_models():
    tx = {"b": MOD + "fossil_bone", "d": MOD + "fossil_dark"}
    els = [box([5.5, 5.5, 0], [10.5, 10.5, 16], "#b")]   # 척추: 가는 중심 + 마디 셋(위로 가시, 옆으로 돌기)
    for z0 in (0.5, 6, 11.5):
        els += [box([4, 4, z0], [12, 12, z0 + 3.5], "#b"),
                box([7, 12, z0 + 0.5], [9, 16, z0 + 2.5], "#b"),
                box([1, 7.5, z0 + 0.75], [4, 9, z0 + 2.75], "#b"),
                box([12, 7.5, z0 + 0.75], [15, 9, z0 + 2.75], "#b")]
    model("fossil_spine", tx, els)
    axis_state("fossil_spine", True)
    model("fossil_limb", tx, [box([6, 0, 6], [10, 16, 10], "#b"), box([5, 0, 5], [11, 3, 11], "#b"),
                              box([5, 13, 5], [11, 16, 11], "#b"), box([5.5, 7, 6], [10.5, 9, 10], "#b")])
    axis_state("fossil_limb", False)
    rib = []                                             # 갈비뼈 둘(척추 방향 x), 안쪽 위(남)에서 바깥 아래(북)로 굽음
    for x in (3, 11):
        for frm, to in (([x, 13, 12], [x + 2, 15, 16]), ([x, 10, 8], [x + 2, 14, 12]), ([x, 6, 5], [x + 2, 11, 8]),
                        ([x, 2, 3], [x + 2, 7, 5]), ([x, 0, 2.5], [x + 2, 3, 4.5])):
            rib.append(box(frm, to, "#b"))
    model("fossil_rib", tx, rib)
    model("fossil_skull", tx, [                          # 주둥이가 북쪽
        box([3, 5, 8], [13, 13, 16], "#b"),              # 머리
        box([3.5, 9, 9], [5, 11.5, 12], "#d"), box([11, 9, 9], [12.5, 11.5, 12], "#d"),   # 눈구멍
        box([4.5, 4, 1], [11.5, 10, 8], "#b"),           # 주둥이
        box([5.5, 5, 0], [10.5, 9, 1], "#b"),
        box([6.5, 8.5, 0.5], [9.5, 10.5, 2.5], "#d"),    # 콧구멍
        box([5, 0, 2], [11, 2.5, 13], "#b"),             # 아래턱
        box([4, 1, 11], [12, 5, 15], "#b"),
    ] + [box([x, 2.5, 2.5], [x + 1, 4, 3.5], "#b") for x in (5, 7, 9.5)]
      + [box([x, 2.5, 5.5], [x + 1, 4, 6.5], "#b") for x in (5, 10)])
    model("fossil_plate", {"p": MOD + "fossil_plate", "b": MOD + "fossil_bone"}, [box([0, 0, 14], [16, 16, 16], "#b", {"north": "#p"})])
    for n in ("fossil_rib", "fossil_skull", "fossil_plate"):
        facing_state(n)
    for n in ("fossil_spine", "fossil_limb", "fossil_rib", "fossil_skull", "fossil_plate"):
        item_model(n, MOD + n)


if __name__ == "__main__":
    fossil_textures()
    fossil_models()
    textures()
    models()
    fish_texture()
    item_tex("improved_fish", fish_icon(False))
    item_tex("cooked_improved_fish", fish_icon(True))
    item_tex("improved_fish_bucket", bucket_icon())
    item_tex("warm_soup", soup_icon())
    print("ok")
