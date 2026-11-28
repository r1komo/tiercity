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


def rifle_3d(models, tex, dump):
    """기본 3D 소총(사용자가 Blockbench로 다시 만들 출발점). 총구가 북쪽(-z), 개머리판이 남쪽(+z).
    텍스처 rifle_3d.png(16x16)는 색 견본 칸: 나무(0,0) 짙은 나무(4,0) 쇠(8,0) 짙은 쇠(12,0) 놋쇠(0,4)."""
    import random
    r = random.Random(5)
    sw = {"wood": (0, 0, (122, 80, 46)), "dwood": (4, 0, (92, 58, 32)), "metal": (8, 0, (78, 80, 86)),
          "dmetal": (12, 0, (40, 41, 45)), "brass": (0, 4, (196, 158, 70))}
    px = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    for _, (ux, uy, c) in sw.items():
        for y in range(uy, uy + 4):
            for x in range(ux, ux + 4):
                n = r.uniform(-7, 7)
                px[y][x] = tuple(max(0, min(255, int(v + n))) for v in c) + (255,)
    write_png(os.path.join(tex, "item", "rifle_3d.png"), 16, 16, px)

    def el(name, frm, to, mat):
        ux, uy, _ = sw[mat]
        uv = [ux + 0.5, uy + 0.5, ux + 3.5, uy + 3.5]
        return {"name": name, "from": frm, "to": to,
                "faces": {d: {"uv": uv, "texture": "#0"} for d in ("north", "south", "east", "west", "up", "down")}}

    elements = [
        el("barrel", [7.5, 9, -8], [8.5, 10, 10], "dmetal"),
        el("front_sight", [7.75, 10, -7.5], [8.25, 10.75, -6.5], "dmetal"),
        el("handguard", [7, 7.5, -2], [9, 9, 10], "wood"),
        el("band", [6.9, 7.4, 2], [9.1, 10.1, 3], "metal"),
        el("receiver", [7, 8, 10], [9, 10.5, 15], "metal"),
        el("bolt_handle", [9, 9.5, 13], [10.5, 10.25, 13.75], "metal"),
        el("bolt_knob", [10.5, 8.75, 12.9], [11.5, 9.75, 13.9], "metal"),
        el("magazine", [7.5, 6.5, 11], [8.5, 8, 14], "dmetal"),
        el("trigger_guard", [7.6, 6, 14], [8.4, 6.5, 16], "dmetal"),
        el("trigger", [7.8, 6.5, 14.5], [8.2, 7.5, 15], "dmetal"),
        el("wrist", [7.25, 7, 15], [8.75, 9.5, 18], "dwood"),
        el("butt", [7, 5, 18], [9, 9.5, 23.5], "wood"),
        el("butt_plate", [7, 5, 23.5], [9, 9.5, 24], "dmetal"),
    ]
    dump(os.path.join(models, "item", "rifle_3d.json"), {
        "credit": "tiercity starter model - edit freely in Blockbench (Java Block/Item)",
        "texture_size": [16, 16],
        "textures": {"0": "tiercity:item/rifle_3d", "particle": "tiercity:item/rifle_3d"},
        "elements": elements,
        "display": {
            "firstperson_righthand": {"rotation": [0, 0, 0], "translation": [2, 1, -2], "scale": [0.9, 0.9, 0.9]},
            "firstperson_lefthand": {"rotation": [0, 0, 0], "translation": [2, 1, -2], "scale": [0.9, 0.9, 0.9]},
            "thirdperson_righthand": {"rotation": [-80, 0, 0], "translation": [0, 4, 3], "scale": [0.8, 0.8, 0.8]},
            "thirdperson_lefthand": {"rotation": [-80, 0, 0], "translation": [0, 4, 3], "scale": [0.8, 0.8, 0.8]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
            "fixed": {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [0.6, 0.6, 0.6]},
            "head": {"rotation": [0, 0, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
        },
    })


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
    # 인벤토리에서는 2D 그림, 손·땅·액자에서는 3D 모델(rifle_3d.json). 3D 모델은 Blockbench로 열어 고치면 된다
    dump(os.path.join(models, "item", "rifle.json"), {"loader": "forge:separate_transforms", "base": {"parent": "tiercity:item/rifle_3d"},
         "perspectives": {"gui": {"parent": "minecraft:item/generated", "textures": {"layer0": "tiercity:item/rifle"}}}})
    if not os.path.exists(os.path.join(models, "item", "rifle_3d.json")) or "--3d" in sys.argv:
        rifle_3d(models, tex, dump)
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
