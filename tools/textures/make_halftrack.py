"""반궤도 차량 텍스처(엔티티 128x128, 아이템 16x16)를 만든다. PIL 없이 순수 파이썬.
상자 목록과 배치 규칙은 src/.../client/HalftrackModel.java의 CUBES와 같아야 한다.
사용: python tools/textures/make_halftrack.py
"""
import os, random, struct, zlib

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "tiercity", "textures")

CUBES = [
    (-7, 10, -10, 14, 8, 24), (7, 15, -6, 4, 9, 22), (-11, 15, -6, 4, 9, 22), (-1, 16, -22, 2, 8, 8),
    (-2, 9, -17, 4, 8, 2), (-4, 6, -17, 8, 3, 8), (-6, 3, -12, 12, 1, 1), (-1, 4, -12, 2, 6, 2),
    (-4, 8, -8, 8, 2, 6), (-4, 4, -2, 8, 4, 1), (-6, 7, -1, 12, 3, 7), (-7, 8, 7, 14, 2, 6),
    (-7, 3, 13, 14, 5, 1), (-1, 5, -19, 2, 2, 2), (8, 13, -8, 2, 2, 26), (-10, 13, -8, 2, 2, 26),
]
OLIVE = (88, 92, 70); DARK = (46, 48, 44); BLACK = (28, 28, 30); LEATHER = (104, 76, 52)
STEEL = (70, 72, 70); LAMP = (232, 220, 170)
COLORS = [OLIVE, "track", "track", "wheel", STEEL, OLIVE, BLACK, STEEL, LEATHER, LEATHER, OLIVE, LEATHER, LEATHER, LAMP, OLIVE, OLIVE]
W = H = 128


def write_png(path, w, h, px):
    raw = b"".join(b"\x00" + b"".join(bytes(px[y][x]) for x in range(w)) for y in range(h))
    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xffffffff)
    data = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
    data += chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(data)


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def entity():
    rnd = random.Random(7)
    px = [[(0, 0, 0, 0)] * W for _ in range(H)]
    u = v = row = 0
    for i, (x, y, z, w, h, d) in enumerate(CUBES):
        rw, rh = 2 * (w + d), d + h
        if u + rw > W:
            u, v, row = 0, v + row, 0
        col = COLORS[i]
        for yy in range(rh):
            for xx in range(rw):
                top = yy < d
                if col == "track":                                   # 궤도: 어두운 고무에 마디 줄
                    c = DARK if (xx + (0 if top else yy)) % 3 else BLACK
                elif col == "wheel":                                 # 바퀴: 검은 고무, 옆면 가운데 휠
                    c = BLACK
                    if not top and xx < d and 2 <= yy - d <= h - 3 and 2 <= xx <= d - 3:
                        c = STEEL
                else:
                    c = shade(col, 1.12 if top else 1.0)
                    c = shade(c, 0.9 + 0.2 * rnd.random())            # 낡은 도장 얼룩
                px[v + yy][u + xx] = c + (255,)
        u += rw
        row = max(row, rh)
    assert v + row <= H, "texture too small"
    write_png(os.path.join(ASSETS, "entity", "halftrack.png"), W, H, px)


def item():
    T = (0, 0, 0, 0)
    art = [
        "................",
        "................",
        "................",
        "......k.........",
        ".....kk.........",
        "....lollllll....",
        "...looooooooll..",
        "..yloooooooooo..",
        "..lllllllllllll.",
        "...wwddddddddd..",
        "..wkwdbdbdbdbd..",
        "...wwddddddddd..",
        "................",
        "................",
        "................",
        "................",
    ]
    pal = {".": T, "k": (28, 28, 30, 255), "l": (60, 64, 50, 255), "o": (96, 100, 76, 255), "y": (232, 220, 170, 255),
           "w": (40, 40, 42, 255), "d": (52, 54, 50, 255), "b": (30, 30, 32, 255)}
    px = [[pal[ch] for ch in r.ljust(16, ".")[:16]] for r in art]
    write_png(os.path.join(ASSETS, "item", "halftrack.png"), 16, 16, px)


if __name__ == "__main__":
    entity()
    item()
    print("ok")
