"""소총, 소총탄, 빈 깡통의 텍스처와 모델 JSON을 만든다. 사용: python tools/textures/make_rifle.py"""
import json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from make_lamps import write_png, ASSETS

C = {".": (0, 0, 0, 0), "w": (122, 80, 46, 255), "W": (92, 58, 32, 255), "l": (150, 102, 60, 255),
     "m": (58, 60, 64, 255), "M": (34, 35, 38, 255), "s": (110, 114, 120, 255),
     "b": (196, 158, 70, 255), "B": (150, 112, 40, 255), "c": (226, 200, 110, 255), "k": (70, 70, 74, 255),
     "a": (176, 180, 186, 255), "A": (132, 136, 142, 255), "r": (170, 46, 40, 255), "R": (120, 30, 28, 255), "y": (210, 200, 160, 255)}

RIFLE = [  # 볼트액션 소총(왼쪽 아래 개머리판 → 오른쪽 위 총구)
    "..............MM",
    ".............Mms",
    "............Mmm.",
    "...........Mmm..",
    "..........wmM...",
    ".........wlw....",
    "........wlMm....",
    ".......wlmmMs...",
    "......wlwmM.s...",
    ".....wlwW.......",
    "....wlwW........",
    "..wwlwW.........",
    ".wllwW..........",
    "wlllW...........",
    "wllW............",
    ".WW.............",
]
ROUND = [  # 소총탄 다섯 발 클립
    "................",
    "................",
    "...k.k.k.k.k....",
    "...c.c.c.c.c....",
    "..bcbcbcbcbcb...",
    "..bbbbbbbbbbb...",
    "..bbbbbbbbbbb...",
    "..bBbBbBbBbBb...",
    "..bBbBbBbBbBb...",
    "..bBbBbBbBbBb...",
    "..bBbBbBbBbBb...",
    "..BBBBBBBBBBB...",
    "..kkkkkkkkkkk...",
    "..mmmmmmmmmmm...",
    "................",
    "................",
]
CAN = [  # 빈 깡통(아이템)
    "................",
    "................",
    "................",
    ".....aAAAAa.....",
    ".....AaaaaA.....",
    ".....aAAAAa.....",
    ".....rrrrrr.....",
    ".....ryyyyr.....",
    ".....ryRRyr.....",
    ".....ryyyyr.....",
    ".....rrrrrr.....",
    ".....aaaaaa.....",
    ".....AAAAAA.....",
    "................",
    "................",
    "................",
]


def draw(rows):
    return [[C[ch] for ch in row] for row in rows]


def main():
    tex = os.path.join(ASSETS, "textures")
    write_png(os.path.join(tex, "item", "rifle.png"), 16, 16, draw(RIFLE))
    write_png(os.path.join(tex, "item", "rifle_round.png"), 16, 16, draw(ROUND))
    write_png(os.path.join(tex, "item", "empty_can.png"), 16, 16, draw(CAN))
    # 깡통 블록: 옆면(빨간 띠 상표, 위아래 은색 테), 윗면(은색 뚜껑, 따개)
    side = [[C["a"]] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            if 4 <= y <= 11: side[y][x] = C["r"] if (y in (4, 11)) else (C["y"] if 6 <= y <= 9 and 3 <= x % 8 <= 5 else C["r"])
            elif y in (0, 15): side[y][x] = C["A"]
    write_png(os.path.join(tex, "block", "empty_can_side.png"), 16, 16, side)
    top = [[C["a"] if (x - 7.5) ** 2 + (y - 7.5) ** 2 < 49 else C["A"] for x in range(16)] for y in range(16)]
    for x in range(6, 10): top[4][x] = C["A"]
    write_png(os.path.join(tex, "block", "empty_can_top.png"), 16, 16, top)

    models = os.path.join(ASSETS, "models")
    def dump(p, d):
        os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(p, "w", encoding="utf-8") as f: json.dump(d, f, indent=1)
    dump(os.path.join(models, "item", "rifle.json"), {"parent": "minecraft:item/handheld", "textures": {"layer0": "tiercity:item/rifle"},
         "display": {"thirdperson_righthand": {"rotation": [0, -90, 40], "translation": [0, 3, 1], "scale": [1.1, 1.1, 0.6]},
                     "firstperson_righthand": {"rotation": [0, -100, 20], "translation": [1.5, 3, 0], "scale": [1.1, 1.1, 0.6]}}})
    dump(os.path.join(models, "item", "rifle_round.json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "tiercity:item/rifle_round"}})
    dump(os.path.join(models, "item", "empty_can.json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "tiercity:item/empty_can"}})
    s, t = "tiercity:block/empty_can_side", "tiercity:block/empty_can_top"
    faces = {d: {"texture": "#s", "uv": [0, 0, 5, 16]} for d in ("north", "south", "east", "west")}
    faces["up"] = {"texture": "#t", "uv": [5.5, 5.5, 10.5, 10.5]}
    faces["down"] = {"texture": "#t", "uv": [5.5, 5.5, 10.5, 10.5]}
    dump(os.path.join(models, "block", "empty_can.json"), {"parent": "minecraft:block/block", "textures": {"s": s, "t": t, "particle": s},
         "elements": [{"from": [5.5, 0, 5.5], "to": [10.5, 7, 10.5], "faces": faces}]})
    with open(os.path.join(ASSETS, "blockstates", "empty_can.json"), "w", encoding="utf-8") as f:
        json.dump({"variants": {"": {"model": "tiercity:block/empty_can"}}}, f, indent=1)
    print("done")


if __name__ == "__main__":
    main()
