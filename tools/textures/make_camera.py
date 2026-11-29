"""카메라 아이템 모델·텍스처, 사진 아이템 모델, 빈 인화지 텍스처를 만든다: python tools/textures/make_camera.py
카메라는 옛 레인지파인더풍: 검은 가죽 몸통, 은색 윗판·아랫판, 앞으로 튀어나온 렌즈, 뷰파인더 창 두 개, 셔터 버튼·다이얼."""
import json, os, random, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from make_lamps import write_png, ASSETS

rnd = random.Random(5)


def tex(name, fn, w=16, h=16):
    px = [[fn(x, y) for x in range(w)] for y in range(h)]
    write_png(os.path.join(ASSETS, "textures", "item", name + ".png"), w, h, px)


def c(r, g, b, a=255):
    return (max(0, min(255, int(r))), max(0, min(255, int(g))), max(0, min(255, int(b))), a)


def leather(x, y):
    k = rnd.uniform(-6, 6) + (4 if (x * 7 + y * 3) % 5 == 0 else 0)
    return c(34 + k, 32 + k, 30 + k)


def metal(x, y):
    k = 12 * ((y % 4) == 0) + rnd.uniform(-4, 4)
    return c(178 + k, 180 + k, 182 + k)


def lens(x, y):
    d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
    if d > 7: return c(28, 28, 30)
    if d > 5.5: return c(60, 60, 64)
    hl = 70 if (x - 5) ** 2 + (y - 5) ** 2 < 4 else 0
    return c(30 + hl, 40 + hl, 62 + hl)


def window(x, y):
    return c(120, 150, 170) if 2 <= y <= 13 else c(60, 60, 64)


def blank(x, y):
    return c(236 + rnd.uniform(-4, 3), 230 + rnd.uniform(-4, 3), 214 + rnd.uniform(-4, 3))


def el(fr, to, faces):
    return {"from": fr, "to": to, "faces": {d: {"texture": "#" + t} for d, t in faces.items()}}


def all6(t):
    return {d: t for d in ("north", "south", "east", "west", "up", "down")}


def main():
    import math
    def body(x, y):
        k = rnd.uniform(-4, 4)
        return c(194 + k, 199 + k, 190 + k)
    def plate(x, y):
        if x in (0, 15) or y in (0, 15): return c(150, 156, 148)
        if (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)): return c(90, 94, 90)
        k = rnd.uniform(-3, 3)
        return c(212 + k, 216 + k, 208 + k)
    def shroud(x, y):
        return c(38 + rnd.uniform(-3, 3), 42, 40)
    def barrel(x, y):
        return c(52, 64, 58) if x % 3 == 0 else c(34 + rnd.uniform(-3, 3), 44, 40)
    def glass(x, y):
        d = math.hypot(x - 7.5, y - 7.5)
        if d > 7.6: return c(30, 34, 32)
        if d > 6.2: return c(70, 80, 76)
        if (x - 5) ** 2 + (y - 5) ** 2 < 5: return c(170, 190, 186)
        if (x - 10) ** 2 + (y - 10) ** 2 < 2: return c(120, 140, 136)
        return c(24 + d * 3, 36 + d * 3, 40 + d * 3)
    def knurl(x, y):
        return c(120, 124, 120) if x % 2 == 0 else c(176, 180, 174)
    def dialtop(x, y):
        d = math.hypot(x - 7.5, y - 7.5)
        if d > 7: return c(140, 146, 140)
        return c(200, 204, 198) if d > 2 else c(150, 156, 150)
    def lcd(x, y):
        if x == 0 or y == 0 or x == 15 or y == 15: return c(70, 74, 70)
        return c(14 + y, 16 + y, 18 + y) if not (x + y == 6 or x + y == 7) else c(46, 50, 54)
    def window(x, y):
        if x in (0, 15) or y in (0, 15): return c(40, 42, 40)
        return c(90 + y * 3, 110 + y * 3, 120 + y * 3)
    def logo(x, y):
        if x in (0, 15) or y in (0, 15): return c(40, 44, 40)
        if x in (4, 11) and 3 <= y <= 13 or y in (3, 7, 10) and 4 <= x <= 11: return c(40, 44, 40)   # 月
        return c(226, 228, 222)
    def strap(x, y):
        return c(22 + rnd.uniform(-3, 3), 22, 24)
    def metal(x, y):
        k = rnd.uniform(-5, 5)
        return c(160 + k, 164 + k, 160 + k)
    for n, f in (("camera_body", body), ("camera_plate", plate), ("camera_shroud", shroud), ("camera_barrel", barrel),
                 ("camera_lens", glass), ("camera_knurl", knurl), ("camera_dial", dialtop), ("camera_lcd", lcd),
                 ("camera_window", window), ("camera_logo", logo), ("camera_strap", strap), ("camera_metal", metal)):
        tex(n, f)
    tex("photo_blank", blank)
    for old in ("camera_leather",):
        q = os.path.join(ASSETS, "textures", "item", old + ".png")
        if os.path.exists(q): os.remove(q)
    FULL = [0, 0, 16, 16]
    def E(fr, to, t, faces=None, rot=None, full=()):
        e = {"from": fr, "to": to, "faces": {}}
        for d in ("north", "south", "east", "west", "up", "down"):
            tt = (faces or {}).get(d, t)
            if tt is None: continue
            e["faces"][d] = {"texture": "#" + tt}
            if d in full: e["faces"][d]["uv"] = FULL
        if rot: e["rotation"] = rot
        return e
    # 앞 = +z(남쪽, 렌즈), 뒤 = -z(북쪽, 화면). 원작 설정화: 옅은 회녹색 몸통, 나사 박힌 앞판 위 마름모 덮개와 렌즈,
    # 윗면 다이얼·버튼 여럿, 오른쪽 끈 고리와 검은 끈, 뒷면 큰 화면·뷰파인더 창·月 로고
    els = [
        E([2.5, 4, 6], [13.5, 11, 10], "body"),
        E([2, 4.5, 6.5], [2.5, 10.5, 9.5], "body"),                                  # 둥근 양끝
        E([13.5, 4.5, 6.5], [14, 10.5, 9.5], "body"),
        E([4, 4.5, 10], [11, 10.5, 10.5], "body", {"south": "plate"}, full=("south",)),
        E([5.25, 5.25, 10.5], [9.75, 9.75, 11], "shroud", rot={"angle": 45, "axis": "z", "origin": [7.5, 7.5, 10.75]}),
        E([5.75, 5.75, 11], [9.25, 9.25, 13.5], "barrel", {"south": "lens"}, full=("south",)),
        E([6.25, 6.25, 13.5], [8.75, 8.75, 14], "barrel", {"south": "lens"}, full=("south",)),
        E([2.7, 8.6, 10], [3.8, 9.7, 10.3], "dial", full=("south",)),                # 앞 작은 다이얼
        E([3, 11, 7], [5.5, 12.2, 9.5], "knurl", {"up": "dial"}, full=("up",)),       # 윗면 큰 다이얼
        E([5.8, 11, 7.6], [7.4, 11.8, 9.2], "knurl", {"up": "dial"}, full=("up",)),
        E([8, 11, 7.8], [9.5, 11.5, 9.3], "metal", {"up": "dial"}, full=("up",)),
        E([9.8, 11, 7.8], [11.3, 11.5, 9.3], "metal", {"up": "dial"}, full=("up",)),
        E([12, 11, 7.5], [13.3, 11.6, 8.8], "metal", {"up": "dial"}, full=("up",)),
        E([14, 9, 7.6], [14.5, 10.2, 8.4], "metal"),                                 # 끈 고리
        E([14.1, 2.5, 7.75], [14.5, 9, 8.25], "strap"),                              # 끈
        E([3, 4.8, 5.7], [10.8, 9.6, 6], "body", {"north": "lcd"}, full=("north",)),  # 뒷면 화면
        E([4.8, 9.9, 5.7], [6.3, 10.7, 6], "body", {"north": "window"}, full=("north",)),
        E([6.8, 9.9, 5.8], [7.6, 10.7, 6], "body", {"north": "logo"}, full=("north",)),
    ]
    textures = {n: "tiercity:item/camera_" + n for n in ("body", "plate", "shroud", "barrel", "lens", "knurl", "dial", "lcd", "window", "logo", "strap", "metal")}
    textures["particle"] = "tiercity:item/camera_body"
    model = {"textures": textures, "elements": els, "display": {
        "gui": {"rotation": [25, -35, 0], "translation": [0, -0.5, 0], "scale": [0.95, 0.95, 0.95]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
        "fixed": {"rotation": [0, 180, 0], "scale": [1, 1, 1]},
        "thirdperson_righthand": {"rotation": [0, 180, 0], "translation": [0, 2, 1], "scale": [0.5, 0.5, 0.5]},
        "firstperson_righthand": {"rotation": [0, 180, 0], "translation": [0, 2, 0], "scale": [0.6, 0.6, 0.6]}}}
    with open(os.path.join(ASSETS, "models", "item", "camera.json"), "w", encoding="utf-8") as f:
        json.dump(model, f, indent=1)
    # 사진: 아이템 렌더러(PhotoItemRenderer)가 그림. 표시값은 item/generated와 같고 액자에서는 크게
    photo = {"parent": "builtin/entity", "gui_light": "front", "textures": {"particle": "tiercity:item/photo_blank"},
             "display": {
                 "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
                 "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
                 "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.55, 0.55, 0.55]},
                 "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
                 "fixed": {"rotation": [0, 180, 0], "scale": [1.6, 1.6, 1.6]}}}
    with open(os.path.join(ASSETS, "models", "item", "photo.json"), "w", encoding="utf-8") as f:
        json.dump(photo, f, indent=1)
    print("ok")


if __name__ == "__main__":
    main()
