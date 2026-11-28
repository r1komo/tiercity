"""조명 전용 블록(LampBlocks)의 텍스처(16x16), 블록 모델, 블록 상태 JSON을 만든다. PIL 없이 순수 파이썬.
사용: python tools/textures/make_lamps.py
"""
import json, os, random, struct, zlib

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "tiercity")
TEX = os.path.join(ASSETS, "textures", "block")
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
    return tuple(max(0, min(255, int(v))) for v in c[:3]) + ((c[3],) if len(c) > 3 else (255,))


def mix(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


class Img:
    def __init__(self, base, seed, noise=8):
        r = random.Random(seed)
        self.px = [[clamp(tuple(v + r.uniform(-noise, noise) for v in base)) for _ in range(16)] for _ in range(16)]

    def rect(self, x0, y0, x1, y1, c, noise=0, seed=1):
        r = random.Random(seed)
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.px[y][x] = clamp(tuple(v + r.uniform(-noise, noise) for v in c))

    def frame(self, x0, y0, x1, y1, c):
        for x in range(x0, x1 + 1):
            self.px[y0][x] = clamp(c); self.px[y1][x] = clamp(c)
        for y in range(y0, y1 + 1):
            self.px[y][x0] = clamp(c); self.px[y][x1] = clamp(c)

    def glow(self, x0, y0, x1, y1, edge, center):
        cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
        rx, ry = max(0.5, (x1 - x0) / 2), max(0.5, (y1 - y0) / 2)
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                d = min(1.0, ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2)
                self.px[y][x] = clamp(mix(center, edge, d))

    def disc(self, cx, cy, r, edge, center):
        for y in range(16):
            for x in range(16):
                d = ((x + 0.5 - cx) ** 2 + (y + 0.5 - cy) ** 2) ** 0.5
                if d <= r:
                    self.px[y][x] = clamp(mix(center, edge, (d / r) ** 1.5))

    def save(self, name):
        write_png(os.path.join(TEX, name + ".png"), 16, 16, self.px)


METAL_D = (52, 55, 58); METAL = (88, 91, 94); METAL_L = (132, 135, 138)
WARM_E = (236, 196, 120); WARM_C = (255, 246, 214)
COOL_E = (196, 220, 236); COOL_C = (248, 252, 255)
OFF_E = (58, 60, 62); OFF_C = (104, 108, 112)
CONCRETE = (168, 168, 164); STONE = (150, 150, 146); WHITE_STONE = (214, 210, 200)


def textures():
    # 공용 등 몸체(어두운 금속, 이음매)
    h = Img(METAL_D, 1, 5); h.frame(0, 0, 15, 15, (40, 42, 44)); h.rect(1, 7, 14, 7, (44, 46, 48)); h.save("lamp_housing")
    # 가로등 렌즈(아래면)
    for on in (True, False):
        l = Img(METAL_D, 2, 3); l.frame(0, 0, 15, 15, (36, 38, 40))
        if on: l.glow(1, 2, 14, 13, WARM_E, WARM_C)
        else: l.glow(1, 2, 14, 13, OFF_E, OFF_C); l.rect(3, 4, 5, 4, (140, 144, 148))
        l.save("street_lamp_lens_" + ("on" if on else "off"))
    # 투광등: 격자 속 LED 칸
    for on in (True, False):
        f = Img(METAL_D, 3, 3)
        for gy in range(3):
            for gx in range(3):
                x0, y0 = 1 + gx * 5, 1 + gy * 5
                if on: f.glow(x0, y0, x0 + 3, y0 + 3, COOL_E, COOL_C)
                else: f.glow(x0, y0, x0 + 3, y0 + 3, OFF_E, OFF_C)
        f.save("flood_light_lens_" + ("on" if on else "off"))
    # 매달린 공장등: 법랑 갓(짙은 녹회색, 아래 가장자리 밝은 띠), 전구
    s = Img((58, 74, 66), 4, 4); s.rect(0, 13, 15, 15, (196, 200, 190), 3, 5); s.rect(0, 0, 15, 1, (44, 56, 50)); s.save("pendant_shade")
    s2 = Img((222, 222, 212), 6, 3); s2.save("pendant_shade_inner")
    for on in (True, False):
        b = Img(WARM_C if on else OFF_C, 7, 2)
        if on: b.glow(0, 0, 15, 15, WARM_E, WARM_C)
        else: b.glow(0, 0, 15, 15, OFF_E, (128, 124, 112))
        b.save("pendant_bulb_" + ("on" if on else "off"))
    # 벽등: 콘크리트 벽에 박힌 가로로 긴 등(금속 테 + 유리)
    w = Img(CONCRETE, 8, 6); w.save("wall_light_top")
    for on in (True, False):
        w = Img(CONCRETE, 8, 6)
        w.rect(3, 5, 12, 10, METAL_D); w.frame(3, 5, 12, 10, (40, 42, 44))
        if on: w.glow(4, 6, 11, 9, WARM_E, WARM_C)
        else: w.glow(4, 6, 11, 9, OFF_E, OFF_C)
        w.save("wall_light_side_" + ("on" if on else "off"))
    # 천장 형광등: 금속 테 안 흰 관 두 줄
    fr = Img(METAL_L, 9, 4); fr.save("ceiling_light_frame")
    for on in (True, False):
        c = Img(METAL_L, 10, 3); c.frame(0, 0, 15, 15, METAL)
        for y0 in (3, 9):
            if on: c.glow(1, y0, 14, y0 + 3, COOL_E, COOL_C)
            else: c.glow(1, y0, 14, y0 + 3, (150, 154, 158), (190, 194, 198))
        c.save("ceiling_light_" + ("on" if on else "off"))
    # 기관차 전조등(꺼진 둥근 렌즈)
    hl = Img((40, 42, 46), 11, 4); hl.disc(8, 8, 6, (24, 26, 28), (24, 26, 28)); hl.disc(8, 8, 5, (70, 72, 70), (150, 150, 138))
    hl.rect(5, 5, 6, 5, (200, 200, 190)); hl.save("headlight_side")
    Img((40, 42, 46), 12, 4).save("headlight_top")
    # 수중등: 금속 몸체, 윗면 동그란 렌즈
    uw = Img(METAL, 13, 5); uw.disc(8, 8, 7, METAL_D, METAL_D); uw.disc(8, 8, 6, (150, 220, 230), (240, 255, 255)); uw.save("underwater_light_top")
    us = Img(METAL, 14, 5); us.rect(0, 0, 15, 2, METAL_D); us.rect(0, 13, 15, 15, METAL_D); us.save("underwater_light_side")
    # 활주로등: 회색 콘크리트에 박힌 작은 등(테두리 금속)
    rt = Img((128, 128, 126), 15, 6); rt.disc(8, 8, 5, METAL_D, METAL_D); rt.disc(8, 8, 4, (240, 220, 160), (255, 250, 230)); rt.save("runway_light_top")
    Img((128, 128, 126), 16, 6).save("runway_light_side")
    # 바닥등: 돌 타일에 젖빛 유리 사각 등
    ft = Img(STONE, 17, 6); ft.frame(0, 0, 15, 15, (126, 126, 122)); ft.rect(3, 3, 12, 12, METAL_D); ft.glow(4, 4, 11, 11, (220, 226, 220), (255, 255, 250)); ft.save("floor_light_top")
    fs = Img(STONE, 18, 6); fs.rect(0, 0, 15, 0, (126, 126, 122)); fs.save("floor_light_side")
    # 사원 벽등: 흰 돌에 아치형 호박색 등
    ws = Img(WHITE_STONE, 19, 5)
    ws.rect(5, 4, 10, 12, (90, 84, 72)); ws.glow(6, 5, 9, 11, (226, 160, 80), (255, 230, 170)); ws.rect(5, 3, 10, 3, (180, 176, 166)); ws.rect(4, 13, 11, 13, (180, 176, 166))
    ws.save("wall_sconce_side")
    Img(WHITE_STONE, 20, 5).save("wall_sconce_top")
    # 기둥 등롱: 젖빛 유리창과 살
    g = Img(WARM_C, 21, 2); g.glow(0, 0, 15, 15, (240, 214, 160), WARM_C)
    for x in (0, 7, 8, 15): g.rect(x, 0, x, 15, METAL_D)
    g.rect(0, 0, 15, 1, METAL_D); g.rect(0, 14, 15, 15, METAL_D); g.save("post_lantern_glass")
    Img(METAL_D, 22, 4).save("post_lantern_metal")
    # 코어: 맥동하는 청록빛(애니메이션 8프레임)
    frames = []
    for i in range(8):
        k = 0.5 + 0.5 * __import__("math").sin(i / 8 * 6.283)
        im = Img((40, 200, 210), 30 + i, 6)
        im.glow(0, 0, 15, 15, mix((30, 150, 170), (60, 220, 230), k), mix((170, 250, 250), (245, 255, 255), k))
        for y in range(0, 16, 4): im.rect(0, y, 15, y, mix((20, 110, 130), (40, 170, 190), k))
        frames.append(im.px)
    px = [row for f in frames for row in f]
    write_png(os.path.join(TEX, "core_light.png"), 16, 16 * 8, px)
    with open(os.path.join(TEX, "core_light.png.mcmeta"), "w", encoding="utf-8") as f:
        json.dump({"animation": {"frametime": 4, "interpolate": True}}, f)


def face(t, uv=None):
    d = {"texture": t}
    if uv: d["uv"] = uv
    return d


def box(frm, to, tex, faces=None):
    """faces: 방향별 텍스처 키 덮어쓰기."""
    fs = {}
    for d in ("north", "south", "east", "west", "up", "down"):
        t = (faces or {}).get(d, tex)
        if t is None: continue
        if d in ("up", "down"): uv = [frm[0], frm[2], to[0], to[2]]
        elif d in ("north", "south"): uv = [frm[0], 16 - to[1], to[0], 16 - frm[1]]
        else: uv = [frm[2], 16 - to[1], to[2], 16 - frm[1]]
        fs[d] = face(t, uv)
    return {"from": frm, "to": to, "faces": fs}


def model(name, data):
    path = os.path.join(ASSETS, "models", "block", name + ".json")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, indent=1)


def state(name, variants):
    with open(os.path.join(ASSETS, "blockstates", name + ".json"), "w", encoding="utf-8") as f:
        json.dump({"variants": variants}, f, indent=1)


def elem_model(textures, elements):
    t = dict(textures)
    t.setdefault("particle", next(iter(textures.values())))
    return {"parent": "minecraft:block/block", "ambientocclusion": False, "textures": t, "elements": elements}


def models():
    for on in (True, False):
        sfx = "_on" if on else "_off"
        model("street_lamp" + sfx, elem_model({"h": MOD + "lamp_housing", "l": MOD + "street_lamp_lens" + sfx}, [
            box([7, 0, 7], [9, 9, 9], "#h"),
            box([2, 9, 3], [14, 13, 13], "#h", {"down": "#l"}),
            box([3, 13, 4], [13, 14, 12], "#h", {"down": None}),
        ]))
        model("flood_light" + sfx, elem_model({"h": MOD + "lamp_housing", "l": MOD + "flood_light_lens" + sfx}, [
            box([6, 0, 6], [10, 4, 10], "#h"),
            box([1, 4, 3], [15, 13, 13], "#h", {"north": "#l", "south": "#l"}),
        ]))
        model("pendant_lamp" + sfx, elem_model({"h": MOD + "lamp_housing", "s": MOD + "pendant_shade", "i": MOD + "pendant_shade_inner",
                                                 "b": MOD + "pendant_bulb" + sfx}, [
            box([6, 13, 6], [10, 16, 10], "#h"),
            box([4, 11, 4], [12, 13, 12], "#s", {"down": None}),
            box([2, 8, 2], [14, 11, 14], "#s", {"down": "#i"}),
            box([6, 5, 6], [10, 8, 10], "#b"),
        ]))
        model("ceiling_light" + sfx, elem_model({"f": MOD + "ceiling_light_frame", "l": MOD + "ceiling_light" + sfx}, [
            box([2, 14, 4], [14, 16, 12], "#f", {"down": "#l"}),
        ]))
        model("wall_light" + sfx, {"parent": "minecraft:block/cube_column",
                                    "textures": {"side": MOD + "wall_light_side" + sfx, "end": MOD + "wall_light_top"}})
    model("headlight", {"parent": "minecraft:block/cube_column", "textures": {"side": MOD + "headlight_side", "end": MOD + "headlight_top"}})
    model("underwater_light", {"parent": "minecraft:block/cube_bottom_top", "textures": {
        "top": MOD + "underwater_light_top", "side": MOD + "underwater_light_side", "bottom": MOD + "underwater_light_side"}})
    model("core_light", {"parent": "minecraft:block/cube_all", "textures": {"all": MOD + "core_light"}})
    model("runway_light", {"parent": "minecraft:block/cube_bottom_top", "textures": {
        "top": MOD + "runway_light_top", "side": MOD + "runway_light_side", "bottom": MOD + "runway_light_side"}})
    model("floor_light", {"parent": "minecraft:block/cube_bottom_top", "textures": {
        "top": MOD + "floor_light_top", "side": MOD + "floor_light_side", "bottom": MOD + "floor_light_side"}})
    model("wall_sconce", {"parent": "minecraft:block/cube_column", "textures": {"side": MOD + "wall_sconce_side", "end": MOD + "wall_sconce_top"}})
    model("post_lantern", elem_model({"g": MOD + "post_lantern_glass", "m": MOD + "post_lantern_metal"}, [
        box([5, 0, 5], [11, 1, 11], "#m"),
        box([5.5, 1, 5.5], [10.5, 10, 10.5], "#g", {"up": None, "down": None}),
        box([4, 10, 4], [12, 12, 12], "#m"),
        box([7, 12, 7], [9, 14, 9], "#m"),
    ]))
    for n in ("street_lamp", "flood_light", "pendant_lamp", "ceiling_light", "wall_light"):
        state(n, {"lit=true": {"model": MOD + n + "_on"}, "lit=false": {"model": MOD + n + "_off"}})
    for n in ("headlight", "underwater_light", "core_light", "runway_light", "floor_light", "wall_sconce", "post_lantern"):
        state(n, {"": {"model": MOD + n}})


if __name__ == "__main__":
    textures()
    models()
    print("done")
