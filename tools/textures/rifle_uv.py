"""3D 소총(rifle_3d.json)의 UV를 부품 재질별로 다시 펴고 256x256 텍스처(rifle_3d.png)를 그린다.
Blockbench에서 모양을 고친 뒤 다시 돌리면 된다: python tools/textures/rifle_uv.py
재질은 요소 이름으로 정한다(handguard/wrist/butt = 나무, charging = 밝은 쇠, trigger/trigger_guard/butt_plate = 검은 쇠, 나머지 = 청색 쇠).
나뭇결은 총 길이(z) 방향으로 이어지게 놓는다. 모양·표시 각도(display)는 건드리지 않는다."""
import json, math, os, random, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from make_lamps import write_png, ASSETS

S = 0.4            # 모델 1픽셀 → UV 0.4 (텍스처 256px = UV 16, 즉 모델 1픽셀 ≈ 6.4 텍스처 픽셀)
P = 16             # UV 1 = 텍스처 16픽셀
YTOP = 9.5
# 재질별 띠(UV v 시작): (옆면, 윗면, 윗면 x 기준)
BANDS = {"wood": (0.3, 3.6, 7.0), "blued": (5.2, 8.1, 7.0), "steel": (9.1, 10.0, 8.5), "dark": (11.1, 13.6, 7.0)}
END_V = 14.5


def material(name):
    n = name.lower()
    if n.startswith(("handguard", "wrist", "butt")) and not n.startswith("butt_plate"): return "wood"
    if n.startswith("charging"): return "steel"
    if n.startswith(("trigger", "butt_plate")): return "dark"
    return "blued"


def r4(v): return round(v, 4)


def reuv(model):
    els = model["elements"]
    z0 = min(e["from"][2] for e in els)
    zmax = max(e["to"][2] for e in els)
    assert (zmax - z0) * S <= 16.0, "총이 너무 길어 UV가 16을 넘음(S를 줄일 것)"
    for e in els:
        f, t = e["from"], e["to"]
        m = material(e.get("name", ""))
        side, top, x0 = BANDS[m]
        sv1, sv2 = side + (YTOP - t[1]) * S, side + (YTOP - f[1]) * S
        faces = {}
        faces["west"] = {"uv": [(f[2] - z0) * S, sv1, (t[2] - z0) * S, sv2]}
        faces["east"] = {"uv": [(zmax - t[2]) * S, sv1, (zmax - f[2]) * S, sv2]}
        tz = [(f[2] - z0) * S, (t[2] - z0) * S]
        tx = [top + (f[0] - x0) * S, top + (t[0] - x0) * S]
        faces["up"] = {"uv": [tz[0], tx[0], tz[1], tx[1]], "rotation": 90}
        faces["down"] = {"uv": [tz[0], tx[0], tz[1], tx[1]], "rotation": 90}
        eu = 0.0 if m == "wood" else 4.0
        ev1, ev2 = END_V + (YTOP - t[1]) * S * 0.6, END_V + (YTOP - f[1]) * S * 0.6
        for d in ("north", "south"):
            faces[d] = {"uv": [eu + (f[0] - 7) * S, ev1, eu + (t[0] - 7) * S, ev2]}
        for d, fc in faces.items():
            fc["uv"] = [r4(max(0.0, min(16.0, v))) for v in fc["uv"]]
            fc["texture"] = "#0"
        e["faces"] = faces


def noise1(seed, n=64):
    rnd = random.Random(seed)
    pts = [rnd.uniform(-1, 1) for _ in range(n + 1)]
    def f(x):
        x = x % n
        i = int(x); a = x - i; a = a * a * (3 - 2 * a)
        return pts[i] * (1 - a) + pts[i + 1] * a
    return f


def clamp(c): return tuple(max(0, min(255, int(v))) for v in c) + (255,)


def paint():
    rnd = random.Random(38)
    W = 256
    px = [[(0, 0, 0, 0)] * W for _ in range(W)]
    g1, g2, g3 = noise1(1), noise1(2), noise1(3)
    for y in range(W):
        v = y / P
        rowj = rnd.uniform(-1, 1)
        for x in range(W):
            u = x / P
            j = rnd.uniform(-1, 1)
            if v < 5.0 or (v >= 14.5 and u < 4):            # 나무(호두나무 결)
                if v >= 14.5:                                # 나무 끝면: 나이테
                    r = math.hypot(u - 2, (v - 15.2) * 2) * 9 + g1(u * 3) * 1.5
                    k = 0.5 + 0.5 * math.sin(r)
                    c = (98 + 18 * k, 60 + 10 * k, 32 + 6 * k)
                else:
                    w = y + 4 * g1(x / 60) + 1.5 * g2(x / 15)    # 결이 천천히 물결침
                    k = 0.5 + 0.5 * math.sin(w * 0.55)
                    line = 1.0 if k > 0.93 else (0.4 if k > 0.8 else 0.0)
                    tone = 10 * g3(x / 40)
                    c = (102 + tone - 28 * line + 8 * k, 64 + tone * 0.6 - 18 * line + 4 * k, 36 + tone * 0.3 - 10 * line + 2 * k)
                    if rnd.random() < 0.004: c = (c[0] + 22, c[1] + 16, c[2] + 10)   # 닳은 자국
                c = (c[0] + j * 4, c[1] + j * 3, c[2] + j * 2)
            elif v < 9.0 or (v >= 14.5):                      # 청색 쇠(총열·기관부)
                sheen = 8 * math.sin(v * 3.1) + 5 * g2(x / 30)
                b = 46 + sheen + rowj * 4 + j * 3
                c = (b, b + 4, b + 12)
                if rnd.random() < 0.002: c = (90, 92, 98)                          # 벗겨진 점
            elif v < 11.0:                                    # 밝은 쇠(노리쇠)
                b = 150 + 14 * math.sin(v * 6) + rowj * 6 + j * 5
                c = (b, b + 3, b + 8)
            else:                                             # 검은 쇠(방아쇠·개머리 판)
                b = 34 + rowj * 3 + j * 3 + 4 * g3(x / 12)
                c = (b, b + 1, b + 4)
                if rnd.random() < 0.005: c = (70, 70, 74)
            px[y][x] = clamp(c)
    return px


def main():
    path = os.path.join(ASSETS, "models", "item", "rifle_3d.json")
    with open(path, encoding="utf-8") as f: model = json.load(f)
    reuv(model)
    model["textures"] = {"0": "tiercity:item/rifle_3d", "particle": "tiercity:item/rifle_3d"}
    model.pop("texture_size", None)
    with open(path, "w", encoding="utf-8") as f: json.dump(model, f, indent=1)
    write_png(os.path.join(ASSETS, "textures", "item", "rifle_3d.png"), 256, 256, paint())
    print("elements", len(model["elements"]))


if __name__ == "__main__":
    main()
