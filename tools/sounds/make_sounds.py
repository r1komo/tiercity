"""층상 도시 환경음 합성(순수 파이썬) → ffmpeg(libvorbis)로 OGG, sounds.json 생성.

사용: python tools/sounds/make_sounds.py        (ffmpeg가 PATH에 있어야 함)
- 시설층 소리는 같은 저음 계열(기계 웅웅거림 41.25Hz)과 같은 큰 홀 잔향을 공유해서 '아직 돌아가는 거대한 설비 하나'처럼 들리게 한다.
  먼 소리(쇠 충격, 김, 붕괴)는 높은 소리를 깎고 잔향 비중을 크게 해서 멀고 무겁게.
- 고리(loop) 소리는 끝과 처음을 교차 페이드로 이어 붙여 끊김 없이 돈다.
"""
import json, math, os, random, struct, subprocess, tempfile, wave

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "tiercity")
OUT = os.path.join(ASSETS, "sounds")
SR = 32000
TAU = 2 * math.pi


# ---------------- 기본 도구 ----------------
def zeros(sec):
    return [0.0] * int(sec * SR)


def white(n, seed):
    r = random.Random(seed)
    return [r.uniform(-1, 1) for _ in range(n)]


def lowpass(x, fc):
    a = 1 - math.exp(-TAU * fc / SR)
    y, out = 0.0, []
    for v in x:
        y += a * (v - y)
        out.append(y)
    return out


def highpass(x, fc):
    lp = lowpass(x, fc)
    return [a - b for a, b in zip(x, lp)]


def biquad_bp(x, f0, q):
    """대역 통과(RBJ, 정점 이득 1)."""
    w = TAU * f0 / SR
    al = math.sin(w) / (2 * q)
    b0, b2 = al, -al
    a0, a1, a2 = 1 + al, -2 * math.cos(w), 1 - al
    b0, b2, a1, a2 = b0 / a0, b2 / a0, a1 / a0, a2 / a0
    x1 = x2 = y1 = y2 = 0.0
    out = []
    for v in x:
        y = b0 * v + b2 * x2 - a1 * y1 - a2 * y2
        x2, x1, y2, y1 = x1, v, y1, y
        out.append(y)
    return out


def brown(n, seed, leak=0.997):
    r = random.Random(seed)
    y, out = 0.0, []
    for _ in range(n):
        y = y * leak + r.uniform(-1, 1) * 0.05
        out.append(y)
    return out


def mix(*tracks):
    n = max(len(t) for t in tracks)
    out = [0.0] * n
    for t in tracks:
        for i, v in enumerate(t):
            out[i] += v
    return out


def gain(x, g):
    return [v * g for v in x]


def add_at(dst, src, at, g=1.0):
    for i, v in enumerate(src):
        j = at + i
        if 0 <= j < len(dst):
            dst[j] += v * g


def env_ad(n, attack, decay_tau):
    a = max(1, int(attack * SR))
    return [(i / a) if i < a else math.exp(-(i - a) / (decay_tau * SR)) for i in range(n)]


def mode(freq, amp, tau, sec, phase=0.0):
    """감쇠하는 사인 하나(쇠의 고유 진동)."""
    n = int(sec * SR)
    return [amp * math.sin(TAU * freq * i / SR + phase) * math.exp(-i / (tau * SR)) for i in range(n)]


def reverb(x, wet=0.5, size=1.0, fb=0.84, damp=0.35, tail=2.0):
    """Schroeder 잔향(콤 4 + 올패스 2). size가 클수록 큰 공간."""
    n = len(x) + int(tail * SR)
    src = x + [0.0] * (n - len(x))
    combs = [int(d * size * SR / 44100) for d in (1557, 1617, 1491, 1422, 1277, 1356)]
    acc = [0.0] * n
    for d in combs:
        buf = [0.0] * d
        idx, lp = 0, 0.0
        for i in range(n):
            o = buf[idx]
            lp = o * (1 - damp) + lp * damp
            buf[idx] = src[i] + lp * fb
            idx = (idx + 1) % d
            acc[i] += o
    for d in (int(225 * size * SR / 44100), int(556 * size * SR / 44100)):
        buf = [0.0] * d
        idx = 0
        out = [0.0] * n
        for i in range(n):
            b = buf[idx]
            v = acc[i]
            o = -v + b
            buf[idx] = v + b * 0.5
            idx = (idx + 1) % d
            out[i] = o
        acc = out
    k = wet / len(combs)
    return [src[i] * (1 - wet) + acc[i] * k for i in range(n)]


def normalize(x, peak=0.9):
    m = max(abs(v) for v in x) or 1.0
    return [v * peak / m for v in x]


def fade_out(x, sec):
    n = int(sec * SR)
    L = len(x)
    for i in range(max(0, L - n), L):
        x[i] *= (L - i) / n
    return x


def loop(y, L):
    """길이 L+F의 신호를 끝과 처음을 교차 페이드로 이어 길이 L의 고리로."""
    F = len(y) - L
    out = y[:L]
    for i in range(F):
        t = i / F
        out[i] = y[i] * math.sqrt(t) + y[L + i] * math.sqrt(1 - t)
    return out


def trim_silence(x, thr=0.003):
    """끝의 거의 무음(최대 크기의 thr배 미만)을 잘라 낸다."""
    thr *= max(abs(v) for v in x) or 1.0
    i = len(x)
    while i > 1 and abs(x[i - 1]) < thr:
        i -= 1
    return x[:i + int(0.02 * SR)]


def save(name, x):
    os.makedirs(OUT, exist_ok=True)
    tmp = os.path.join(tempfile.gettempdir(), "tiercity_" + name + ".wav")
    with wave.open(tmp, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(b"".join(struct.pack("<h", max(-32767, min(32767, int(v * 32767)))) for v in x))
    dst = os.path.join(OUT, name + ".ogg")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", tmp, "-c:a", "libvorbis", "-q:a", "4", "-ac", "1", dst], check=True)
    os.remove(tmp)
    print("  ", name, "%.1fs" % (len(x) / SR))


# ---------------- 시설층 ----------------
F0 = 41.25          # 기계 웅웅거림 기본음(8초에 330번 → 고리에 딱 맞음). 다른 시설 소리도 이 계열로


def facility_drone():
    L, F = 8 * SR, 2 * SR
    n = L + F
    t = [i / SR for i in range(n)]
    tones = [0.0] * n
    for f, a in ((F0, 1.0), (2 * F0, 0.55), (82.625, 0.35), (3 * F0, 0.18), (4 * F0, 0.08)):
        for i in range(n):
            tones[i] += a * math.sin(TAU * f * t[i])
    thrum = [1 + 0.28 * math.sin(TAU * 1.25 * t[i]) for i in range(n)]     # 터빈 회전(8초에 10번)
    tones = [tones[i] * thrum[i] for i in range(n)]
    rum = lowpass(lowpass(brown(n, 11), 140), 140)
    rum = normalize(rum, 0.6)
    band = biquad_bp(white(n, 12), 160, 0.9)
    band = [band[i] * (0.6 + 0.4 * math.sin(TAU * 1.25 * t[i] + 1.0)) for i in range(n)]
    whine = [0.012 * math.sin(TAU * 1650 * t[i]) * (0.7 + 0.3 * math.sin(TAU * 0.125 * t[i])) for i in range(n)]
    y = mix(gain(tones, 0.35), rum, gain(band, 0.25), whine)
    y = lowpass(y, 900)
    return normalize(loop(y, L), 0.55)


def far(x, lp=900, wet=0.75, size=1.6):
    """먼 소리: 높은 소리 깎기 + 큰 홀 잔향 위주."""
    return reverb(lowpass(lowpass(x, lp), lp * 1.4), wet=wet, size=size, fb=0.87, damp=0.45, tail=3.5)


def facility_clang(seed):
    r = random.Random(seed)
    base = F0 * r.choice((1.5, 1.75, 2.0)) * r.uniform(0.97, 1.03)
    sec = 3.0
    x = zeros(sec)
    for ratio, amp, tau in ((1, 1.0, 1.6), (1.59, 0.7, 1.2), (2.14, 0.55, 0.9), (2.83, 0.4, 0.7), (3.6, 0.3, 0.5), (4.4, 0.12, 0.35), (6.1, 0.05, 0.2)):
        add_at(x, mode(base * ratio * r.uniform(0.99, 1.01), amp, tau, sec, r.random() * TAU), 0)
    hit = lowpass(white(int(0.05 * SR), seed), 1200)
    add_at(x, [v * math.exp(-i / (0.012 * SR)) for i, v in enumerate(hit)], 0, 2.0)
    if r.random() < 0.6:                                                          # 되울리는 두 번째 작은 충격
        add_at(x, gain(x[:int(1.2 * SR)], 0.35), int(r.uniform(0.25, 0.5) * SR))
    return normalize(trim_silence(fade_out(far(x, 700, 0.8, 1.8), 1.0)), 0.9)


def facility_groan(seed):
    """배관 열팽창 삐걱임: 마찰로 생기는 펄스열(빠르기가 미끄러짐) → 쇠 파이프 공명."""
    r = random.Random(seed)
    sec = r.uniform(2.2, 3.2)
    n = int(sec * SR)
    r0, r1 = r.uniform(14, 22), r.uniform(26, 40)
    if r.random() < 0.5:
        r0, r1 = r1, r0
    x = [0.0] * n
    ph = 0.0
    for i in range(n):
        u = i / n
        rate = r0 + (r1 - r0) * (0.5 - 0.5 * math.cos(math.pi * u)) + 3 * math.sin(TAU * 2.3 * u)
        ph += rate / SR
        if ph >= 1:
            ph -= 1
            x[i] = r.uniform(0.6, 1.0)
    env = [math.sin(math.pi * min(1, i / n * 1.1)) ** 1.5 for i in range(n)]
    x = [x[i] * env[i] for i in range(n)]
    body = mix(*(gain(biquad_bp(x, f, q), a) for f, q, a in ((F0 * 4.5, 12, 1.0), (F0 * 10.5, 16, 0.6), (F0 * 17, 18, 0.35), (F0 * 27, 20, 0.2))))
    body = lowpass(body, 1800)
    return normalize(trim_silence(fade_out(reverb(body, wet=0.55, size=1.3, fb=0.84, damp=0.4, tail=2.5), 0.8)), 0.85)


def facility_steam(seed):
    r = random.Random(seed)
    sec = r.uniform(3.0, 4.2)
    n = int(sec * SR)
    hiss = highpass(white(n, seed), 900)
    hiss = biquad_bp(hiss, r.uniform(1300, 1800), 0.6)
    att, hold = 0.08, r.uniform(1.0, 1.8)
    env = []
    for i in range(n):
        t = i / SR
        e = t / att if t < att else (1.0 if t < att + hold else math.exp(-(t - att - hold) / 0.5))
        env.append(e * (0.85 + 0.15 * math.sin(TAU * 7 * t)))
    x = [hiss[i] * env[i] for i in range(n)]
    thump = mode(F0 * 2, 0.8, 0.15, 0.6)                                          # 밸브 여는 쿵
    add_at(x, thump, 0)
    return normalize(trim_silence(fade_out(far(x, 1500, 0.72, 1.6), 1.0)), 0.75)


def facility_flow(seed):
    """배관 속 물 흐름: 둔한 흐름 소리 + 꾸르륵 거품(위로 휘는 짧은 소리), 파이프 안이라 먹먹하게."""
    r = random.Random(seed)
    sec = r.uniform(3.0, 4.0)
    n = int(sec * SR)
    flow = lowpass(biquad_bp(white(n, seed), 260, 0.8), 600)
    env = [math.sin(math.pi * i / n) ** 0.6 for i in range(n)]
    x = [flow[i] * env[i] * 0.5 for i in range(n)]
    t = r.uniform(0.1, 0.4)
    while t < sec - 0.3:
        f0 = r.uniform(180, 320)
        d = r.uniform(0.03, 0.07)
        m = int(d * SR)
        ph = 0.0
        bub = []
        for i in range(m):
            f = f0 * (1 + 1.2 * i / m)
            ph += TAU * f / SR
            bub.append(math.sin(ph) * math.sin(math.pi * i / m))
        add_at(x, bub, int(t * SR), r.uniform(0.4, 1.0))
        t += r.expovariate(9)
    x = lowpass(x, 900)
    return normalize(trim_silence(fade_out(reverb(x, wet=0.35, size=0.7, fb=0.8, damp=0.5, tail=1.2), 0.5)), 0.7)


# ---------------- 비와 바람 ----------------
def rain_deck():
    """위층 판에 내리는 가벼운 비가 아래에서 들리는 소리: 성기고 부드러운 톡톡 + 아주 작은 쉬- 소리(폭풍 느낌이 나지 않게)."""
    L, F = 8 * SR, 2 * SR
    n = L + F
    r = random.Random(21)
    pat = [0.0] * n
    for i in range(n):
        if r.random() < 0.004:                                                    # 성긴 빗방울
            pat[i] = r.uniform(0.3, 1.0) * (1 if r.random() < 0.5 else -1)
    taps = [0.0] * n
    for i, v in enumerate(pat):                                                   # 빗방울 하나 = 짧고 둥근 톡(높은 소리 없이)
        if v:
            f = r.uniform(380, 700)
            m = int(0.025 * SR)
            for j in range(m):
                if i + j < n:
                    taps[i + j] += v * math.sin(TAU * f * j / SR) * math.exp(-j / (0.006 * SR))
    taps = lowpass(taps, 1400)
    bed = lowpass(biquad_bp(white(n, 22), 700, 0.5), 1600)
    t = [i / SR for i in range(n)]
    swell = [0.8 + 0.2 * math.sin(TAU * 0.125 * x) for x in t]                   # 8초에 한 번 살짝 오르내림
    y = [(0.75 * a + 0.12 * b) * w for a, b, w in zip(normalize(taps), normalize(bed), swell)]
    y = reverb(y, wet=0.2, size=0.9, fb=0.7, damp=0.6, tail=0.0)[:n]
    return normalize(loop(y, L), 0.4)


def summit_wind():
    L, F = 10 * SR, 2 * SR
    n = L + F
    t = [i / SR for i in range(n)]
    gust = [0.55 + 0.25 * math.sin(TAU * 0.1 * x) + 0.15 * math.sin(TAU * 0.3 * x + 1) + 0.08 * math.sin(TAU * 0.7 * x + 2) for x in t]
    lo = biquad_bp(white(n, 31), 320, 0.6)
    hi = biquad_bp(white(n, 32), 900, 2.5)
    whistle = biquad_bp(white(n, 33), 690, 25)
    y = [lo[i] * gust[i] + 0.25 * hi[i] * gust[i] ** 2 + 0.3 * whistle[i] * max(0, gust[i] - 0.6) for i in range(n)]
    y = lowpass(y, 1500)
    return normalize(loop(y, L), 0.5)


def plip(x, at, f0=520, f1=760, d=0.018, g=0.2):
    m = int(d * SR)
    ph = 0.0
    s = []
    for i in range(m):
        ph += TAU * (f0 + (f1 - f0) * i / m) / SR
        s.append(math.sin(ph) * math.sin(math.pi * i / m))
    add_at(x, s, at, g)


def drip(partials, seed, sec, plip_g=0.2, wet=0.1, lp=2400, thud=0.0):
    """빗방울이 물건에 떨어지는 소리: 고유 진동 몇 개 + 둥근 톡. thud = 둔탁한 충격(짧은 저음 잡음) 비중, lp = 높은 소리 깎기."""
    r = random.Random(seed)
    x = zeros(sec)
    k = r.uniform(0.95, 1.05)
    for f, a, tau in partials:
        add_at(x, mode(f * k, a, tau, sec, r.random() * TAU), 0)
    if thud:
        h = lowpass(lowpass(white(int(0.03 * SR), seed + 7), 900), 900)
        add_at(x, [v * math.exp(-i / (0.006 * SR)) for i, v in enumerate(h)], 0, thud)
    plip(x, 0, g=plip_g)
    x = lowpass(lowpass(x, lp), lp * 1.5)
    x = reverb(x, wet=wet, size=0.5, fb=0.7, damp=0.5, tail=0.3)
    return normalize(trim_silence(fade_out(x, 0.08)), 0.8)


DRIPS = {
    # 이름: (고유 진동 (Hz, 크기, 감쇠초), 길이, 추가 인자). 깡통은 공명이 거의 없는 둔탁한 톡, 나머지도 높은 소리를 깎아 날카롭지 않게
    "drip_can": [((430, 1.0, 0.025), (690, 0.6, 0.018), (1010, 0.3, 0.012)), 0.25, dict(thud=1.2, lp=1600, plip_g=0.1, wet=0.05)],
    "drip_drum": [((96, 1.0, 0.4), (152, 0.7, 0.3), (231, 0.4, 0.2), (370, 0.15, 0.12)), 1.0, dict(thud=0.6, lp=1200)],
    "drip_metal": [((300, 1.0, 0.09), (640, 0.35, 0.05), (1050, 0.1, 0.03)), 0.4, dict(thud=0.6, lp=1300, plip_g=0.12, wet=0.05)],
    "drip_glass": [((1650, 1.0, 0.05), (2480, 0.45, 0.035)), 0.3, dict(thud=0.2, lp=2600, plip_g=0.12)],
}


def ruins_collapse(seed):
    r = random.Random(seed)
    sec = 3.5
    x = zeros(sec)
    t = 0.0
    big = 1.0
    while t < 2.2:
        m = int(r.uniform(0.01, 0.06) * SR)
        burst = lowpass(white(m, r.randrange(1 << 30)), r.uniform(400, 1200))
        burst = [v * math.exp(-i / (0.3 * m)) for i, v in enumerate(burst)]
        add_at(x, burst, int(t * SR), big * r.uniform(0.3, 1.0))
        t += r.expovariate(14 if t > 0.3 else 30)
        big *= 0.97
    add_at(x, mode(55, 0.6, 0.4, 1.2), 0)
    return normalize(trim_silence(fade_out(far(x, 800, 0.7, 1.7), 0.8)), 0.85)


# ---------------- 등록 ----------------
EVENTS = {
    # 이벤트: (파일 목록, attenuation_distance(없으면 기본 16))
    "facility.drone": (["facility_drone"], None),
    "facility.clang": (["facility_clang_%d" % i for i in range(3)], 64),
    "facility.groan": (["facility_groan_%d" % i for i in range(3)], 24),
    "facility.steam": (["facility_steam_%d" % i for i in range(2)], 64),
    "facility.flow": (["facility_flow_%d" % i for i in range(2)], 14),
    "rain.deck": (["rain_deck"], None),
    "rain.drip_can": (["drip_can_%d" % i for i in range(3)], 14),
    "rain.drip_drum": (["drip_drum_%d" % i for i in range(2)], 16),
    "rain.drip_metal": (["drip_metal_%d" % i for i in range(3)], 16),
    "rain.drip_glass": (["drip_glass_%d" % i for i in range(2)], 12),
    "summit.wind": (["summit_wind"], None),
    "ruins.collapse": (["ruins_collapse_%d" % i for i in range(2)], 64),
}


def main():
    print("합성 중…")
    save("facility_drone", facility_drone())
    for i in range(3):
        save("facility_clang_%d" % i, facility_clang(100 + i))
        save("facility_groan_%d" % i, facility_groan(200 + i))
    for i in range(2):
        save("facility_steam_%d" % i, facility_steam(300 + i))
        save("facility_flow_%d" % i, facility_flow(400 + i))
        save("ruins_collapse_%d" % i, ruins_collapse(500 + i))
    save("rain_deck", rain_deck())
    save("summit_wind", summit_wind())
    for name, (parts, sec, kw) in DRIPS.items():
        for i in range(len(EVENTS["rain." + name][0])):
            save("%s_%d" % (name, i), drip(parts, sum(map(ord, name)) + i, sec, **kw))
    sj = {}
    for ev, (files, att) in EVENTS.items():
        sounds = []
        for f in files:
            e = {"name": "tiercity:" + f}
            if att:
                e["attenuation_distance"] = att
            sounds.append(e)
        sj[ev] = {"sounds": sounds}
    with open(os.path.join(ASSETS, "sounds.json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(sj, f, indent=2)
    print("ok", len(EVENTS), "events")


if __name__ == "__main__":
    main()
