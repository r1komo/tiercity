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
    tex("camera_leather", leather)
    tex("camera_metal", metal)
    tex("camera_lens", lens)
    tex("camera_window", window)
    tex("photo_blank", blank)
    front = dict(all6("leather"))
    model = {
        "textures": {"leather": "tiercity:item/camera_leather", "metal": "tiercity:item/camera_metal", "lens": "tiercity:item/camera_lens",
                     "window": "tiercity:item/camera_window", "particle": "tiercity:item/camera_metal"},
        "elements": [
            el([2, 5, 6], [14, 10, 10], front),                                       # 몸통(가죽)
            el([2, 10, 6], [14, 12, 10], all6("metal")),                              # 윗판
            el([2, 4, 6], [14, 5, 10], all6("metal")),                                # 아랫판
            el([5.5, 5, 10], [10.5, 10, 11.5], all6("metal")),                        # 렌즈 받침
            el([6, 5.5, 11.5], [10, 9.5, 14], dict(all6("leather"), south="lens")),   # 렌즈 경통
            el([3, 10.5, 10], [5, 11.5, 10.2], dict(all6("metal"), south="window")),  # 뷰파인더 창
            el([11, 10.5, 10], [13, 11.5, 10.2], dict(all6("metal"), south="window")),
            el([11, 12, 7], [12.5, 12.8, 8.5], all6("metal")),                        # 셔터 버튼
            el([3, 12, 7], [5.5, 13, 9.5], all6("metal")),                            # 다이얼
            el([7, 12, 7.5], [9, 13.5, 9.5], all6("metal")),                          # 액세서리 슈
        ],
        "display": {
            "gui": {"rotation": [25, -35, 0], "translation": [0, -1, 0], "scale": [0.85, 0.85, 0.85]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
            "fixed": {"rotation": [0, 180, 0], "scale": [0.9, 0.9, 0.9]},
            "thirdperson_righthand": {"rotation": [0, 180, 0], "translation": [0, 2, 1], "scale": [0.55, 0.55, 0.55]},
            "firstperson_righthand": {"rotation": [0, 160, 0], "translation": [0, 2, 0], "scale": [0.6, 0.6, 0.6]},
        },
    }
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
