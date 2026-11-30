"""판 아래 비의 텍스처(RainRenderer, PuddleRenderer). PIL 없이 순수 파이썬.
사용: python tools/textures/make_rain.py [--preview 파일.png]
- rain_streaks.png 128x256: 왼쪽 64칸 = 가랑비(가늘고 짧고 성긴 방울 + 아주 옅은 물안개 점), 오른쪽 64칸 = 소나기(조금 길고 촘촘).
  가로 64픽셀 = 비 줄기 한 장(1칸), 세로 256픽셀 = 4칸, 위아래로 이어짐. 방울 머리(아래)가 가장 진하고 꼬리(위)로 옅어진다.
- puddle.png 64x64(4칸마다 반복): 물 표면의 은은한 얼룩과 비친 빛 줄. 색과 투명도는 그릴 때 정점 색으로.
- puddle_spot.png 64x64: 물방울이 떨어지는 곳의 작은 물 고임(둥글고 가장자리가 울퉁불퉁, 바깥은 옅은 젖은 테).
- ripple.png 32x32: 물결 고리(바깥 고리 + 옅은 안쪽 고리).
"""
import math, os, random, struct, sys, zlib

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "tiercity", "textures", "environment")


def write_png(path, w, h, px):
    raw = b"".join(b"\x00" + b"".join(bytes(px[y][x]) for x in range(w)) for y in range(h))

    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xffffffff)

    data = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
    data += chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(data)


def clamp(v, lo=0, hi=255):
    return max(lo, min(hi, int(round(v))))


def smooth(a, b, x):
    t = max(0.0, min(1.0, (x - a) / (b - a)))
    return t * t * (3 - 2 * t)


# ---------------- 비 줄기 ----------------
def streaks():
    W, H = 128, 256
    col = (226, 233, 246)
    alpha = [[0.0] * W for _ in range(H)]

    def put(x, y, a):
        y %= H
        alpha[y][x] = min(1.0, alpha[y][x] + a)

    def drop(r, x0, x1, n, l0, l1, a0, a1, thick):
        used = []
        for _ in range(n):
            for _try in range(30):
                x = r.randint(x0 + 2, x1 - 3)
                y = r.randrange(H)
                if all(abs(x - ux) > 1 or min(abs(y - uy), H - abs(y - uy)) > 40 for ux, uy in used):
                    break
            used.append((x, y))
            L = r.randint(l0, l1)
            peak = r.uniform(a0, a1)
            for k in range(L):                                   # k=0 머리(아래) → 위로 꼬리
                a = peak * (1 - k / L) ** 1.4
                put(x, y - k, a)
                if thick and r.random() < 0.6:
                    put(x + 1, y - k, a * 0.28)

    r = random.Random(7)
    drop(r, 0, 64, 10, 7, 14, 0.45, 0.75, False)                   # 가랑비: 가늘고 짧고 성김
    for _ in range(26):                                            # 물안개 같은 아주 작은 점
        put(r.randint(1, 62), r.randrange(H), r.uniform(0.12, 0.25))
    drop(r, 64, 128, 30, 16, 34, 0.55, 0.9, True)                 # 소나기
    return [[(col[0], col[1], col[2], clamp(alpha[y][x] * 255)) for x in range(W)] for y in range(H)]


# ---------------- 물 표면 ----------------
def pnoise(x, y, period, seed):
    """주기 period(격자 칸)로 이어지는 값 잡음 0~1."""
    def lat(i, j):
        i %= period
        j %= period
        h = (i * 73856093 ^ j * 19349663 ^ seed * 83492791) & 0xffffffff
        h = (h ^ (h >> 13)) * 1274126177 & 0xffffffff
        return ((h ^ (h >> 16)) & 0xffff) / 65535.0
    ix, iy = int(math.floor(x)), int(math.floor(y))
    fx, fy = x - ix, y - iy
    ux, uy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a, b, c, d = lat(ix, iy), lat(ix + 1, iy), lat(ix, iy + 1), lat(ix + 1, iy + 1)
    return a + (b - a) * ux + (c - a) * uy + (a - b - c + d) * ux * uy


def water_value(x, y, size=64):
    n = 0.55 * pnoise(x / size * 4, y / size * 4, 4, 1) + 0.3 * pnoise(x / size * 8, y / size * 8, 8, 2) + 0.15 * pnoise(x / size * 16, y / size * 16, 16, 3)
    v = 196 + (n - 0.5) * 56
    # 비친 빛: 군데군데만 옅게 밝은 얼룩(줄무늬가 반복돼 보이지 않게 잡음으로 끊음)
    s = math.sin((x * 1.0 + y * 2.0) / size * 2 * math.pi + 3 * pnoise(x / size * 4, y / size * 4, 4, 5)) * 0.5 + 0.5
    v += 16 * smooth(0.75, 0.97, s) * smooth(0.5, 0.8, pnoise(x / size * 4, y / size * 4, 4, 9))
    return v


def puddle():
    S = 64
    return [[(clamp(water_value(x, y) * 0.96), clamp(water_value(x, y)), clamp(water_value(x, y) * 1.03), 255) for x in range(S)] for y in range(S)]


def puddle_spot():
    S = 64
    r = random.Random(3)
    ph = [r.uniform(0, 6.28) for _ in range(3)]
    out = []
    for y in range(S):
        row = []
        for x in range(S):
            dx, dy = (x + 0.5 - S / 2) / (S / 2), (y + 0.5 - S / 2) / (S / 2)
            d = math.hypot(dx, dy)
            th = math.atan2(dy, dx)
            edge = 0.66 + 0.08 * math.sin(3 * th + ph[0]) + 0.05 * math.sin(5 * th + ph[1]) + 0.03 * math.sin(9 * th + ph[2])
            a = 1 - smooth(edge - 0.1, edge, d)                     # 물
            a = max(a, 0.32 * (1 - smooth(edge + 0.02, edge + 0.3, d)))   # 바깥 젖은 테
            v = water_value(x, y)
            row.append((clamp(v * 0.96), clamp(v), clamp(v * 1.03), clamp(a * 255)))
        out.append(row)
    return out


def ripple():
    S = 32
    out = []
    for y in range(S):
        row = []
        for x in range(S):
            d = math.hypot(x + 0.5 - S / 2, y + 0.5 - S / 2)
            a = math.exp(-((d - 13.2) / 1.3) ** 2) + 0.4 * math.exp(-((d - 8.0) / 1.1) ** 2)
            row.append((236, 241, 250, clamp(min(1.0, a) * 255)))
        out.append(row)
    return out


def preview(path, images):
    """확인용: 어두운 회색 바탕에 텍스처를 4배로 나란히."""
    K = 2
    W = sum(len(im[0]) * K + 8 for im in images) + 8
    H = max(len(im) * K for im in images) + 16
    canvas = [[(40, 42, 46, 255) for _ in range(W)] for _ in range(H)]
    ox = 8
    for im in images:
        for y in range(len(im) * K):
            for x in range(len(im[0]) * K):
                r, g, b, a = im[y // K][x // K]
                br, bg, bb, _ = canvas[8 + y][ox + x]
                t = a / 255
                canvas[8 + y][ox + x] = (clamp(br + (r - br) * t), clamp(bg + (g - bg) * t), clamp(bb + (b - bb) * t), 255)
        ox += len(im[0]) * K + 8
    write_png(path, W, H, canvas)


def main():
    imgs = {"rain_streaks": streaks(), "puddle": puddle(), "puddle_spot": puddle_spot(), "ripple": ripple()}
    for name, im in imgs.items():
        write_png(os.path.join(OUT, name + ".png"), len(im[0]), len(im), im)
        print("  ", name, "%dx%d" % (len(im[0]), len(im)))
    if "--preview" in sys.argv:
        preview(sys.argv[sys.argv.index("--preview") + 1], list(imgs.values()))


if __name__ == "__main__":
    main()
