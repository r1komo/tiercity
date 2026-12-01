"""층상 도시 환경음 합성(순수 파이썬) → ffmpeg(libvorbis)로 OGG, sounds.json 생성.

사용: python tools/sounds/make_sounds.py [이름 앞부분 ...]   (ffmpeg가 PATH에 있어야 함. 이름을 주면 그 소리만 다시 만든다)
- 시설층 소리는 같은 저음 계열(기계 웅웅거림 41.25Hz)과 같은 큰 홀 잔향을 공유해서 '아직 돌아가는 거대한 설비 하나'처럼 들리게 한다.
  먼 소리(쇠 충격, 김, 붕괴)는 높은 소리를 깎고 잔향 비중을 크게 해서 멀고 무겁게.
- 고리(loop) 소리는 끝과 처음을 교차 페이드로 이어 붙여 끊김 없이 돈다.
"""
import json, math, os, random, struct, subprocess, sys, tempfile, wave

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


ONLY = None          # 명령줄에 이름 앞부분을 주면 그것만 다시 만든다(나머지 OGG는 그대로)


def wanted(name):
    return ONLY is None or any(name.startswith(o) for o in ONLY)


def save(name, x, right=None):
    """모노(x) 또는 스테레오(x = 왼쪽, right = 오른쪽). 스테레오는 위치 없이 도는 고리 소리에만 쓴다."""
    os.makedirs(OUT, exist_ok=True)
    tmp = os.path.join(tempfile.gettempdir(), "tiercity_" + name + ".wav")
    ch = 1 if right is None else 2
    q = lambda v: struct.pack("<h", max(-32767, min(32767, int(v * 32767))))
    with wave.open(tmp, "wb") as w:
        w.setnchannels(ch)
        w.setsampwidth(2)
        w.setframerate(SR)
        if right is None:
            w.writeframes(b"".join(q(v) for v in x))
        else:
            w.writeframes(b"".join(q(a) + q(b) for a, b in zip(x, right)))
    dst = os.path.join(OUT, name + ".ogg")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", tmp, "-c:a", "libvorbis", "-q:a", "4", "-ac", str(ch), dst], check=True)
    os.remove(tmp)
    print("  ", name, "%.1fs" % (len(x) / SR), "stereo" if right else "")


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


# ---------------- 둘레의 비(스테레오 고리)와 빗방울 하나하나 ----------------
def burst(r, f, tau, q=1.2, sec=0.012):
    """빗방울 하나가 단단한 곳에 닿는 짧은 '톡': 빠르게 사라지는 잡음을 대역 통과."""
    m = int(sec * SR)
    k = 1.0 / (tau * SR)
    raw = [r.uniform(-1, 1) * math.exp(-i * k) for i in range(m)]
    return biquad_bp(raw, f, q)


def bubble(r, f0, rise, d, tau, att=0.0015):
    """물에 떨어진 방울의 '퐁': 위로 휘는 사인(갇힌 공기 방울의 울림)."""
    m = int((d + 4 * tau) * SR)
    ph, out = 0.0, []
    a = att * SR
    for i in range(m):
        t = i / SR
        f = f0 * (1 + (rise - 1) * min(1.0, t / d))
        ph += TAU * f / SR
        e = (i / a if i < a else 1.0) * math.exp(-t / tau)
        out.append(math.sin(ph) * e)
    return out


def scatter(L, R, r, rate, sec, make, width=1.0):
    """초당 rate개의 소리를 무작위 때·좌우 위치에 흩뿌린다(먼 귀는 조금 늦고 작게)."""
    t = r.expovariate(rate)
    while t < sec:
        x, amp = make(r)
        pan = 0.5 + (r.random() - 0.5) * width
        gl, gr = math.cos(pan * math.pi / 2), math.sin(pan * math.pi / 2)
        lag = int(abs(pan - 0.5) * 2 * 0.0004 * SR)
        i = int(t * SR)
        add_at(L, x, i + (lag if pan > 0.5 else 0), amp * gl)
        add_at(R, x, i + (lag if pan < 0.5 else 0), amp * gr)
        t += r.expovariate(rate)


def rain_near(shower):
    """둘레의 비(스테레오 고리 12초). 가랑비: 성긴 작은 '톡'과 옅은 '쉬-', 가끔 웅덩이 '퐁'. 소나기: 더 촘촘하고 조금 굵은 방울, '퐁'이 잦고 바닥 소리가 두꺼움.
    높은 소리는 3.3~3.6kHz 위를 깎아 날카롭지 않게, 좁은 거리의 작은 잔향."""
    L, F = 12 * SR, 2 * SR
    n = L + F
    sec = n / SR
    r = random.Random(61 if shower else 51)
    near = 55 if shower else 16
    mid = 520 if shower else 150
    plink = 8 if shower else 2.2
    fl, fh = (750, 1900) if shower else (1000, 2300)
    Lc, Rc = [0.0] * n, [0.0] * n
    scatter(Lc, Rc, r, mid, sec, lambda q: (burst(q, q.uniform(fl * 0.9, fh * 0.85), q.uniform(0.0004, 0.0009), 1.0, 0.006), q.uniform(0.04, 0.16)))
    scatter(Lc, Rc, r, near, sec, lambda q: (burst(q, q.uniform(fl, fh), q.uniform(0.0006, 0.0014), 1.3), q.uniform(0.25, 1.0) ** 1.5))
    scatter(Lc, Rc, r, plink, sec, lambda q: (bubble(q, q.uniform(650, 1100), q.uniform(1.3, 1.6), q.uniform(0.02, 0.035), q.uniform(0.008, 0.015)),
                                               q.uniform(0.05, 0.14)))
    if shower:                                                                 # 처마·차양에서 떨어지는 굵은 방울
        scatter(Lc, Rc, r, 1.5, sec, lambda q: (mix(burst(q, q.uniform(900, 1400), 0.0012, 1.0), mode(q.uniform(300, 480), 0.4, 0.008, 0.05)),
                                                q.uniform(0.3, 0.7)), 0.8)
    out = []
    tt = [i / SR for i in range(n)]
    for ch, seed in ((Lc, 71), (Rc, 72)):
        bed = lowpass(biquad_bp(white(n, seed + (10 if shower else 0)), 1500 if shower else 1700, 0.45), 3000)
        bed = normalize(bed, 1.0)
        g = 0.07 if shower else 0.035
        y = [ch[i] + bed[i] * g * (0.85 + 0.1 * math.sin(TAU * tt[i] / 6.0 + seed) + 0.05 * math.sin(TAU * tt[i] / 2.4)) for i in range(n)]
        y = lowpass(lowpass(y, 3400 if shower else 3000), 5000)
        y = reverb(y, wet=0.14, size=0.75, fb=0.72, damp=0.55, tail=0.0)[:n]
        out.append(loop(y, L))
    return level_rms(out, 0.075 if shower else 0.05)


def level_rms(chans, target):
    """크기를 피크가 아니라 평균(RMS)으로 맞추고, 가끔 튀는 가까운 방울은 부드럽게 눌러 0.95를 넘지 않게."""
    rms = math.sqrt(sum(v * v for c in chans for v in c) / sum(len(c) for c in chans)) or 1.0
    k = target / rms
    return tuple([0.95 * math.tanh(v * k / 0.95) for v in c] for c in chans)


def rain_roof():
    """머리 위 지붕(콘크리트·쇠판)에 떨어지는 비를 안에서 들을 때: 먹먹한 '톡톡'과 낮은 울림, 방 잔향. 스테레오 고리 10초."""
    L, F = 10 * SR, 2 * SR
    n = L + F
    sec = n / SR
    r = random.Random(81)
    Lc, Rc = [0.0] * n, [0.0] * n

    def tap(q):
        x = mix(lowpass(lowpass(burst(q, q.uniform(500, 800), 0.002, 0.8, 0.02), 700), 700), mode(q.uniform(120, 230), 0.25, 0.018, 0.08))
        return x, q.uniform(0.2, 1.0) ** 1.5
    scatter(Lc, Rc, r, 70, sec, tap, 0.8)
    out = []
    for ch, seed in ((Lc, 91), (Rc, 92)):
        bed = normalize(lowpass(lowpass(white(n, seed), 420), 420), 1.0)
        y = [ch[i] + bed[i] * 0.05 for i in range(n)]
        y = lowpass(y, 1100)
        y = reverb(y, wet=0.3, size=0.6, fb=0.78, damp=0.5, tail=0.0)[:n]
        out.append(loop(y, L))
    m = max(max(abs(v) for v in out[0]), max(abs(v) for v in out[1]))
    return [v * 0.45 / m for v in out[0]], [v * 0.45 / m for v in out[1]]


def finish(x, lp, wet, pk=0.75, tail=0.25):
    x = lowpass(lowpass(x, lp), lp * 1.5)
    x = reverb(x, wet=wet, size=0.5, fb=0.68, damp=0.55, tail=tail)
    return normalize(trim_silence(fade_out(x, 0.05)), pk)


def drip_soft(seed):
    """돌·콘크리트에 떨어진 방울: 부드러운 '톡' + 튀어 흩어지는 작은 방울 몇 개 + 짧은 몸통 울림."""
    r = random.Random(seed)
    x = zeros(0.16)
    add_at(x, burst(r, r.uniform(1200, 1800), r.uniform(0.0006, 0.001), 1.0, 0.012), 0, 1.0)
    add_at(x, mode(r.uniform(380, 520), 0.25, 0.006, 0.04), 0)
    t = r.uniform(0.004, 0.01)
    for i in range(r.randint(3, 6)):
        add_at(x, burst(r, r.uniform(1500, 2400), 0.0004, 1.2, 0.004), int(t * SR), r.uniform(0.12, 0.35) * 0.8 ** i)
        t += r.uniform(0.004, 0.012)
    return finish(x, 3000, 0.08)


def drip_puddle(seed):
    """얕은 웅덩이에 떨어진 방울: 작은 '톡' 뒤에 위로 휘는 '퐁', 가끔 작은 두 번째 방울."""
    r = random.Random(seed)
    x = zeros(0.3)
    add_at(x, burst(r, r.uniform(900, 1200), 0.0005, 1.0, 0.006), 0, 0.35)
    add_at(x, bubble(r, r.uniform(680, 1120), r.uniform(1.35, 1.7), r.uniform(0.02, 0.04), r.uniform(0.01, 0.018)), int(r.uniform(0.002, 0.007) * SR), 1.0)
    if r.random() < 0.4:
        add_at(x, bubble(r, r.uniform(900, 1300), 1.4, 0.02, 0.008), int(r.uniform(0.02, 0.05) * SR), 0.35)
    return finish(x, 2600, 0.1)


def drip_wood(seed):
    """나무에 떨어진 방울: 짧고 속이 빈 '톡'."""
    r = random.Random(seed)
    x = zeros(0.25)
    f0 = r.uniform(190, 260)
    for ratio, amp, tau in ((1, 1.0, 0.028), (1.62, 0.55, 0.018), (2.6, 0.25, 0.01)):
        add_at(x, mode(f0 * ratio, amp, tau, 0.2, r.random() * TAU), 0)
    add_at(x, lowpass(burst(r, 1000, 0.0015, 0.7, 0.01), 1500), 0, 1.5)
    return finish(x, 2000, 0.08)


def drip_leaf(seed):
    """잎·풀·천에 떨어진 방울: 부드러운 '툭' + 잎이 떠는 짧은 사각임 + 잎에서 다시 떨어지는 작은 방울."""
    r = random.Random(seed)
    x = zeros(0.2)
    add_at(x, burst(r, r.uniform(700, 1100), 0.0025, 0.7, 0.02), 0, 1.0)
    rust = lowpass(white(int(0.08 * SR), seed + 3), 2000)
    add_at(x, [v * math.exp(-i / (0.025 * SR)) for i, v in enumerate(rust)], int(0.004 * SR), 0.12)
    for i in range(2):
        add_at(x, burst(r, r.uniform(1100, 1600), 0.0006, 1.0, 0.006), int(r.uniform(0.03, 0.09) * SR), r.uniform(0.15, 0.3))
    return finish(x, 2600, 0.06)


# ---------------- 건설 기계 ----------------
def machine_hum():
    """구동음(고리 6초): 50Hz 전동기와 배음, 유압 펌프의 작은 울림, 낮은 덜덜거림. 높은 소리는 1kHz 위를 깎음."""
    L, F = 6 * SR, SR
    n = L + F
    t = [i / SR for i in range(n)]
    x = [0.0] * n
    for f, a in ((50, 1.0), (100, 0.6), (150, 0.3), (200, 0.15), (300, 0.06)):
        for i in range(n):
            x[i] += a * math.sin(TAU * f * t[i])
    mod = [1 + 0.15 * math.sin(TAU * 0.5 * t[i]) + 0.05 * math.sin(TAU * 3.0 * t[i]) for i in range(n)]
    x = [x[i] * mod[i] for i in range(n)]
    pump = [0.05 * math.sin(TAU * 375 * t[i]) * (0.6 + 0.4 * math.sin(TAU * 1.5 * t[i])) for i in range(n)]
    rum = normalize(lowpass(lowpass(brown(n, 41), 180), 180), 0.5)
    band = gain(biquad_bp(white(n, 42), 420, 0.8), 0.12)
    y = lowpass(mix(gain(x, 0.3), pump, rum, band), 1000)
    return normalize(loop(y, L), 0.55)


def machine_step(seed):
    """긴 다리가 땅을 딛는 소리: 유압 '쉬-' 끝에 땅이 울리는 묵직한 '쿵'(40~55Hz, 길게), 다리 관절의 둔한 쇠 울림, 부스러기."""
    r = random.Random(seed)
    x = zeros(1.6)
    hs = int(0.22 * SR)
    hiss = lowpass(biquad_bp(white(hs, seed), r.uniform(600, 800), 0.7), 1500)
    add_at(x, [v * (i / hs) ** 1.5 for i, v in enumerate(hiss)], 0, 0.18)
    at = int(0.22 * SR)
    th = lowpass(lowpass(white(int(0.1 * SR), seed + 1), 200), 200)
    add_at(x, [v * math.exp(-i / (0.035 * SR)) for i, v in enumerate(th)], at, 3.5)
    add_at(x, mode(r.uniform(40, 48), 1.0, 0.35, 0.6), at)
    add_at(x, mode(r.uniform(70, 82), 0.5, 0.18, 0.4), at)
    for f, a, tau in ((r.uniform(150, 175), 0.35, 0.16), (r.uniform(330, 370), 0.15, 0.08), (r.uniform(610, 660), 0.05, 0.04)):
        add_at(x, mode(f, a, tau, 0.3, r.random() * TAU), at + int(0.012 * SR))
    tt = 0.25
    for i in range(r.randint(4, 8)):
        add_at(x, burst(r, r.uniform(700, 1300), 0.0008, 1.0, 0.008), int(tt * SR), r.uniform(0.04, 0.1))
        tt += r.uniform(0.03, 0.09)
    x = reverb(x, wet=0.18, size=0.9, fb=0.72, damp=0.55, tail=0.0)[:len(x)]
    return finish(x, 1400, 0.25, 0.9, 0.6)


def machine_strike(seed):
    """다리 끝이 콘크리트를 내리찍는 소리: 날카로운 쇠 '깡'(원작의 계속 울리던 쇠 부딪는 소리) + 묵직한 '쿵' + 콘크리트 금 가는 부스럭."""
    r = random.Random(seed)
    x = zeros(1.4)
    th = lowpass(lowpass(white(int(0.05 * SR), seed), 1800), 1800)
    add_at(x, [v * math.exp(-i / (0.008 * SR)) for i, v in enumerate(th)], 0, 2.2)
    add_at(x, mode(r.uniform(55, 68), 1.0, 0.25, 0.8), 0)
    add_at(x, mode(r.uniform(95, 110), 0.45, 0.12, 0.5), 0)
    for f, a, tau in ((r.uniform(190, 215), 0.5, 0.35), (r.uniform(420, 470), 0.32, 0.22), (r.uniform(870, 940), 0.14, 0.12),
                      (r.uniform(1380, 1480), 0.05, 0.06)):
        add_at(x, mode(f, a, tau, 0.9, r.random() * TAU), int(0.002 * SR))
    tt = 0.02
    for i in range(r.randint(8, 14)):
        add_at(x, burst(r, r.uniform(900, 2200), 0.0006, 1.0, 0.006), int(tt * SR), r.uniform(0.05, 0.16))
        tt += r.uniform(0.01, 0.05)
    x = reverb(x, wet=0.22, size=1.1, fb=0.75, damp=0.5, tail=0.0)[:len(x)]
    return finish(x, 2600, 0.25, 0.9, 0.5)


def machine_crumble(seed):
    """찍힌 블록이 부서져 무너지는 소리: 크게 쪼개지는 '쩍', 갈리는 소리, 떨어지는 덩어리들의 둔한 충돌, 낮은 울림."""
    r = random.Random(seed)
    x = zeros(2.2)
    cr = lowpass(biquad_bp(white(int(0.12 * SR), seed), r.uniform(700, 900), 0.6), 2400)
    add_at(x, [v * math.exp(-i / (0.03 * SR)) for i, v in enumerate(cr)], 0, 1.2)
    add_at(x, mode(r.uniform(48, 58), 0.7, 0.4, 1.2), 0)
    gr = int(0.6 * SR)
    grind = lowpass(biquad_bp(white(gr, seed + 1), 420, 0.5), 1200)
    add_at(x, [v * math.sin(math.pi * i / gr) * 0.5 for i, v in enumerate(grind)], int(0.05 * SR), 0.5)
    tt = 0.25
    for i in range(r.randint(5, 9)):
        g = r.uniform(0.35, 1.0)
        th = lowpass(lowpass(white(int(0.04 * SR), seed + 10 + i), 380), 380)
        add_at(x, [v * math.exp(-i2 / (0.015 * SR)) for i2, v in enumerate(th)], int(tt * SR), 1.6 * g)
        add_at(x, mode(r.uniform(80, 140), 0.3 * g, 0.07, 0.3), int(tt * SR))
        for k in range(r.randint(2, 5)):
            add_at(x, burst(r, r.uniform(1000, 2000), 0.0005, 1.0, 0.005), int((tt + r.uniform(0, 0.08)) * SR), r.uniform(0.03, 0.1) * g)
        tt += r.uniform(0.08, 0.22)
        if tt > 1.9:
            break
    x = reverb(x, wet=0.25, size=1.2, fb=0.76, damp=0.55, tail=0.0)[:len(x)]
    return finish(x, 2200, 0.25, 0.9, 0.6)


def robot_tone(x, at, f0, f1, d, g):
    """자율 기계의 작은 전자음 하나: 둥근 사인(약한 2배음), f0 → f1로 미끄러짐, 부드러운 시작·끝."""
    n = int(d * SR)
    ph = 0.0
    for i in range(n):
        f = f0 + (f1 - f0) * i / n
        ph += TAU * f / SR
        e = min(1.0, i / (0.006 * SR)) * min(1.0, (n - i) / (0.02 * SR))
        j = at + i
        if j < len(x):
            x[j] += g * e * (math.sin(ph) + 0.18 * math.sin(2 * ph))


def robot_beep(seed):
    """자율 기계가 혼자 내는 작은 신호음: 낮고 부드러운 두세 음(날카롭지 않게)."""
    r = random.Random(seed)
    x = zeros(0.7)
    t = 0.0
    for i in range(r.randint(2, 3)):
        f = r.choice((660, 740, 880, 990))
        d = r.uniform(0.06, 0.12)
        robot_tone(x, int(t * SR), f, f * r.uniform(0.97, 1.04), d, 0.5)
        t += d + r.uniform(0.03, 0.07)
    return finish(x, 2600, 0.12, 0.6, 0.3)


def robot_talk(seed):
    """말을 걸면 대답하는 소리: 짧은 음 여러 개가 말하듯 오르내림."""
    r = random.Random(seed)
    x = zeros(1.3)
    t, f = 0.0, r.uniform(620, 760)
    for i in range(r.randint(5, 8)):
        d = r.uniform(0.04, 0.1)
        f2 = max(520, min(1100, f * r.uniform(0.85, 1.2)))
        robot_tone(x, int(t * SR), f, f2, d, 0.45)
        f = f2
        t += d + r.uniform(0.015, 0.05)
    return finish(x, 2600, 0.12, 0.6, 0.3)


def robot_step(seed):
    """가는 다리가 바닥을 딛는 소리: 짧은 서보 '지잉'과 가벼운 쇠 '톡'."""
    r = random.Random(seed)
    x = zeros(0.4)
    n = int(0.12 * SR)
    ph = 0.0
    f0 = r.uniform(170, 210)
    for i in range(n):
        ph += TAU * (f0 + 60 * i / n) / SR
        x[i] += 0.12 * math.sin(math.pi * i / n) * (math.sin(ph) + 0.4 * math.sin(3 * ph))
    at = int(0.12 * SR)
    for f, a, tau in ((r.uniform(420, 480), 0.5, 0.03), (r.uniform(950, 1050), 0.2, 0.015)):
        add_at(x, mode(f, a, tau, 0.15, r.random() * TAU), at)
    add_at(x, lowpass(burst(r, 1200, 0.0008, 1.0, 0.01), 2000), at, 0.6)
    return finish(x, 2400, 0.08, 0.6, 0.2)


# ---------------- 승강기(원작 3화의 낡은 임시 승강기) ----------------
def elevator_run():
    """움직이는 동안의 고리(8초): 낡은 권양기 전동기의 낮은 웅웅거림, 쇠사슬이 도르래를 지나는 규칙적인 '착착', 발굽이 레일을 긁는 소리, 가끔 삐걱임."""
    L, F = 8 * SR, SR
    n = L + F
    r = random.Random(81)
    t = [i / SR for i in range(n)]
    x = [0.0] * n
    for f, a in ((60, 1.0), (120, 0.5), (180, 0.22), (240, 0.08)):
        for i in range(n):
            x[i] += a * math.sin(TAU * f * t[i])
    x = [v * (1 + 0.2 * math.sin(TAU * 0.25 * t[i])) * 0.25 for i, v in enumerate(x)]
    rum = normalize(lowpass(lowpass(brown(n, 82), 140), 140), 0.45)
    out = mix(x, rum)
    k = 0.0
    while k < (L + F) / SR - 0.1:                                       # 사슬 마디(초당 약 4.5번)
        add_at(out, lowpass(burst(r, r.uniform(700, 1000), 0.002, 1.4, 0.03), 1600), int(k * SR), r.uniform(0.18, 0.28))
        add_at(out, mode(r.uniform(320, 360), 0.08, 0.03, 0.08), int(k * SR))
        k += 0.222 + r.uniform(-0.01, 0.01)
    scrape = gain(biquad_bp(white(n, 83), 1500, 2.5), 0.05)
    scrape = [v * (0.4 + 0.6 * max(0.0, math.sin(TAU * 0.5 * t[i] + 1.0))) for i, v in enumerate(scrape)]
    out = mix(out, scrape)
    for c in (1.3, 5.1):                                                # 삐걱임 두 번
        m = int(0.5 * SR)
        f0 = r.uniform(230, 300)
        ph, g = 0.0, []
        for i in range(m):
            ph += TAU * f0 * (1 + 0.15 * math.sin(TAU * 3 * i / SR)) / SR
            g.append(math.sin(ph) * math.sin(math.pi * i / m) * (0.6 + 0.4 * math.sin(TAU * 31 * i / SR)))
        add_at(out, g, int(c * SR), 0.1)
    out = reverb(lowpass(out, 2200), wet=0.25, size=0.8, fb=0.7, damp=0.5, tail=0.5)[:n]
    return normalize(loop(out, L), 0.6)


def elevator_start():
    """출발: 쇠 걸쇠가 풀리는 '철컥', 접이문이 닫히며 덜그럭, 전동기가 낮게 돌기 시작."""
    r = random.Random(84)
    x = zeros(1.6)
    add_at(x, lowpass(burst(r, 900, 0.004, 1.0, 0.05), 2000), 0, 0.8)
    for f, a, tau in ((310, 0.5, 0.25), (590, 0.3, 0.15), (1130, 0.12, 0.08)):
        add_at(x, mode(f, a, tau, 0.6), 0)
    t = 0.12
    for i in range(6):                                                  # 접이문 살이 부딪는 덜그럭
        add_at(x, lowpass(burst(r, r.uniform(1100, 1600), 0.002, 1.5, 0.02), 2400), int(t * SR), r.uniform(0.2, 0.4))
        t += r.uniform(0.03, 0.07)
    m = int(1.2 * SR)
    ph = 0.0
    for i in range(m):                                                  # 전동기 돌기 시작(올라가는 웅)
        u = i / m
        ph += TAU * (25 + 35 * min(1.0, u * 1.5)) / SR
        x[int(0.35 * SR) + i] += 0.35 * min(1.0, u * 3) * (math.sin(ph) + 0.4 * math.sin(2 * ph))
    return normalize(fade_out(reverb(lowpass(x, 2600), wet=0.3, size=0.8, fb=0.72, damp=0.45, tail=0.6), 0.3), 0.8)


def elevator_stop():
    """도착: 전동기가 잦아들고 제동기가 '쿵' 물리며 객실이 쇠 소리를 내며 흔들려 멈춤, 걸쇠 '철컥'."""
    r = random.Random(85)
    x = zeros(1.8)
    m = int(0.6 * SR)
    ph = 0.0
    for i in range(m):
        u = i / m
        ph += TAU * (60 - 35 * u) / SR
        x[i] += 0.3 * (1 - u) * (math.sin(ph) + 0.4 * math.sin(2 * ph))
    at = int(0.55 * SR)
    add_at(x, lowpass(white(int(0.08 * SR), 86), 300), at, 0.9)
    for f, a, tau in ((72, 0.8, 0.35), (260, 0.45, 0.3), (515, 0.25, 0.2), (980, 0.1, 0.1)):
        add_at(x, mode(f, a, tau, 1.0), at)
    add_at(x, lowpass(burst(r, 1000, 0.003, 1.0, 0.04), 2200), int(1.05 * SR), 0.5)
    add_at(x, mode(640, 0.2, 0.1, 0.3), int(1.05 * SR))
    return normalize(fade_out(reverb(lowpass(x, 2400), wet=0.35, size=0.9, fb=0.75, damp=0.45, tail=0.7), 0.3), 0.85)


def elevator_jolt():
    """덜컥: 쇠가 미끄러지며 긁히는 비명, 크게 '쾅' 내려앉음, 객실 전체가 울리고 사슬이 떨림."""
    r = random.Random(87)
    x = zeros(3.0)
    m = int(0.45 * SR)
    ph = 0.0
    for i in range(m):                                                  # 긁히는 비명(내려가는 음)
        u = i / m
        ph += TAU * (520 - 220 * u) * (1 + 0.02 * math.sin(TAU * 37 * i / SR)) / SR
        x[i] += 0.25 * math.sin(math.pi * u) * (math.sin(ph) + 0.5 * math.sin(2.01 * ph))
    add_at(x, gain(biquad_bp(white(m, 88), 1800, 3.0), 0.3), 0)
    at = int(0.4 * SR)
    add_at(x, lowpass(white(int(0.1 * SR), 89), 260), at, 1.2)
    for f, a, tau in ((55, 1.0, 0.6), (190, 0.6, 0.5), (430, 0.4, 0.4), (870, 0.2, 0.25), (1460, 0.08, 0.15)):
        add_at(x, mode(f, a, tau, 2.0, r.random() * TAU), at)
    t = 0.5
    for i in range(10):                                                 # 사슬 떨림
        add_at(x, lowpass(burst(r, r.uniform(800, 1300), 0.002, 1.5, 0.02), 2000), int(t * SR), r.uniform(0.1, 0.3) * 0.85 ** i)
        t += r.uniform(0.04, 0.12)
    return normalize(fade_out(reverb(lowpass(x, 2600), wet=0.4, size=1.2, fb=0.8, damp=0.4, tail=1.0), 0.5), 0.9)


# ---------------- 웅덩이 밟기 ----------------
def puddle_step(seed):
    """얕은 웅덩이를 밟는 '찰박': 발바닥이 물을 누르는 둔한 '툭', 짧게 흩어지는 물 잡음, 작은 방울 몇 개가 다시 떨어짐."""
    r = random.Random(seed)
    x = zeros(0.45)
    add_at(x, lowpass(burst(r, r.uniform(250, 380), 0.006, 0.8, 0.05), 900), 0, 0.6)
    m = int(r.uniform(0.07, 0.11) * SR)
    sw = biquad_bp(white(m, r.randrange(1 << 30)), r.uniform(1500, 2200), 0.7)
    sw = [v * math.sin(math.pi * i / m) ** 0.7 * math.exp(-i / (0.5 * m)) for i, v in enumerate(sw)]
    add_at(x, sw, int(0.005 * SR), 0.9)
    t = r.uniform(0.03, 0.06)
    for i in range(r.randint(3, 6)):
        add_at(x, bubble(r, r.uniform(800, 1500), r.uniform(1.2, 1.6), 0.015, 0.008), int(t * SR), r.uniform(0.1, 0.3) * 0.8 ** i)
        t += r.uniform(0.02, 0.06)
    return finish(x, 3400, 0.06, 0.7)


def puddle_land(seed):
    """뛰어내려 웅덩이에 착지: 묵직한 '첨벙', 넓게 흩어지는 물보라, 튀어 오른 물방울들이 잇따라 떨어짐."""
    r = random.Random(seed)
    x = zeros(1.0)
    add_at(x, lowpass(burst(r, r.uniform(180, 260), 0.012, 0.7, 0.09), 700), 0, 1.0)
    m = int(r.uniform(0.18, 0.25) * SR)
    sw = biquad_bp(white(m, r.randrange(1 << 30)), r.uniform(1200, 1700), 0.6)
    sw = [v * math.sin(math.pi * i / m) ** 0.5 * math.exp(-i / (0.45 * m)) for i, v in enumerate(sw)]
    add_at(x, sw, int(0.004 * SR), 1.0)
    t = r.uniform(0.08, 0.14)
    for i in range(r.randint(10, 15)):
        add_at(x, bubble(r, r.uniform(700, 1600), r.uniform(1.2, 1.7), 0.018, 0.01), int(t * SR), r.uniform(0.12, 0.35) * 0.9 ** i)
        if r.random() < 0.5:
            add_at(x, burst(r, r.uniform(1800, 2800), 0.0005, 1.2, 0.006), int((t + 0.003) * SR), 0.15)
        t += r.uniform(0.02, 0.07)
    return finish(x, 3200, 0.08, 0.8)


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
    "rain.drip_can": (["drip_can_%d" % i for i in range(4)], 14),
    "rain.drip_drum": (["drip_drum_%d" % i for i in range(3)], 16),
    "rain.drip_metal": (["drip_metal_%d" % i for i in range(4)], 16),
    "rain.drip_glass": (["drip_glass_%d" % i for i in range(3)], 12),
    "rain.near_light": (["rain_near_light"], None),
    "rain.near_shower": (["rain_near_shower"], None),
    "rain.roof": (["rain_roof"], None),
    "rain.drip_soft": (["drip_soft_%d" % i for i in range(5)], 10),
    "rain.drip_puddle": (["drip_puddle_%d" % i for i in range(6)], 12),
    "rain.drip_wood": (["drip_wood_%d" % i for i in range(3)], 12),
    "rain.drip_leaf": (["drip_leaf_%d" % i for i in range(4)], 10),
    "machine.hum": (["machine_hum"], 32),
    "machine.step": (["machine_step_%d" % i for i in range(3)], 48),
    "machine.strike": (["machine_strike_%d" % i for i in range(3)], 48),
    "machine.crumble": (["machine_crumble_%d" % i for i in range(3)], 40),
    "robot.beep": (["robot_beep_%d" % i for i in range(4)], 16),
    "robot.talk": (["robot_talk_%d" % i for i in range(3)], 16),
    "robot.step": (["robot_step_%d" % i for i in range(3)], 12),
    "summit.wind": (["summit_wind"], None),
    "ruins.collapse": (["ruins_collapse_%d" % i for i in range(2)], 64),
    "elevator.run": (["elevator_run"], 32),
    "elevator.start": (["elevator_start"], 32),
    "elevator.stop": (["elevator_stop"], 32),
    "elevator.jolt": (["elevator_jolt"], 64),
    "puddle.step": (["puddle_step_%d" % i for i in range(5)], 12),
    "puddle.land": (["puddle_land_%d" % i for i in range(3)], 16),
}


def job(name, f, *args, **kw):
    """이름이 골라졌을 때만 합성하고 저장(f가 (왼쪽, 오른쪽)을 돌려주면 스테레오)."""
    if not wanted(name):
        return
    x = f(*args, **kw)
    if isinstance(x, tuple):
        save(name, *x)
    else:
        save(name, x)


def main():
    global ONLY
    ONLY = sys.argv[1:] or None
    print("합성 중…", "(" + ", ".join(ONLY) + "만)" if ONLY else "")
    job("facility_drone", facility_drone)
    for i in range(3):
        job("facility_clang_%d" % i, facility_clang, 100 + i)
        job("facility_groan_%d" % i, facility_groan, 200 + i)
    for i in range(2):
        job("facility_steam_%d" % i, facility_steam, 300 + i)
        job("facility_flow_%d" % i, facility_flow, 400 + i)
        job("ruins_collapse_%d" % i, ruins_collapse, 500 + i)
    job("rain_deck", rain_deck)
    job("summit_wind", summit_wind)
    for name, (parts, sec, kw) in DRIPS.items():
        for i in range(len(EVENTS["rain." + name][0])):
            job("%s_%d" % (name, i), drip, parts, sum(map(ord, name)) + i, sec, **kw)
    job("rain_near_light", rain_near, False)
    job("rain_near_shower", rain_near, True)
    job("rain_roof", rain_roof)
    job("machine_hum", machine_hum)
    job("elevator_run", elevator_run)
    job("elevator_start", elevator_start)
    job("elevator_stop", elevator_stop)
    job("elevator_jolt", elevator_jolt)
    for i in range(5):
        job("puddle_step_%d" % i, puddle_step, 900 + i)
    for i in range(3):
        job("puddle_land_%d" % i, puddle_land, 950 + i)
    for name, f in (("drip_soft", drip_soft), ("drip_puddle", drip_puddle), ("drip_wood", drip_wood), ("drip_leaf", drip_leaf),
                    ("machine_strike", machine_strike), ("machine_crumble", machine_crumble), ("machine_step", machine_step),
                    ("robot_beep", robot_beep), ("robot_talk", robot_talk), ("robot_step", robot_step)):
        ev = name.replace("_", ".", 1) if name.startswith(("machine", "robot")) else "rain." + name
        for i in range(len(EVENTS[ev][0])):
            job("%s_%d" % (name, i), f, 700 + sum(map(ord, name)) * 3 + i)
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
