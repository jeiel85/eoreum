"""Makes every sound and the music of the game (assets/sound/*.ogg). Nothing is recorded or taken from elsewhere: ice, snow, wood and strings are worked out here.

python tools/sound.py [name ...]     (needs numpy, scipy and ffmpeg)
"""
import subprocess, sys
from pathlib import Path
import numpy as np
from scipy.signal import butter, sosfilt, fftconvolve
R = 44100; OUT = Path(__file__).resolve().parent.parent / "assets/sound"; rng = np.random.default_rng(3)

def t(s): return np.arange(int(R * s)) / R
def noise(s): return rng.standard_normal(int(R * s))
def band(x, lo, hi, order=2):
    lo = max(lo, 20); hi = min(hi, R / 2 - 200); return sosfilt(butter(order, [lo, hi], "band", fs=R, output="sos"), x)
def low(x, f, order=2): return sosfilt(butter(order, f, "low", fs=R, output="sos"), x)
def high(x, f, order=2): return sosfilt(butter(order, f, "high", fs=R, output="sos"), x)
def decay(s, k, attack=.001): x = t(s); return np.exp(-k * x) * np.minimum(1, x / attack)
def mix(*parts):
    """(when, sound, how loud) laid over one another."""
    n = max(int(R * a) + len(x) for a, x, _ in parts); out = np.zeros(n)
    for a, x, g in parts: i = int(R * a); out[i:i + len(x)] += x * g
    return out
def room(x, s=.5, wet=.25, tone=3500):
    ir = low(noise(s) * np.exp(-6.5 / s * t(s)), tone); ir /= np.sqrt((ir ** 2).sum()); return mix((0, x, 1), (.012, fftconvolve(x, ir), wet))
def grains(s, count, lo, hi, k, shape=lambda u: 1):
    """Many tiny clicks of ice: thick at first, then thinning out."""
    out = np.zeros(int(R * s))
    for _ in range(count):
        u = rng.random() ** 1.8; at = int(u * s * R * .9); f = rng.uniform(lo, hi); d = rng.uniform(.01, .05); g = np.sin(2 * np.pi * f * t(d) + rng.random() * 6) * decay(d, k / d, .0004) * rng.uniform(.3, 1) * shape(u); end = min(len(out), at + len(g)); out[at:end] += g[:end - at]
    return out
def glass(f, s, k=9): x = t(s); return sum(a * np.sin(2 * np.pi * f * m * x + p) * np.exp(-k * q * x) for m, a, q, p in ((1, 1, 1, 0), (2.76, .5, 1.7, 1), (5.4, .28, 2.6, 2), (8.93, .12, 3.6, 3))) * np.minimum(1, x / .0008)
def boom(f0, f1, s, k): x = t(s); f = f1 + (f0 - f1) * np.exp(-x * 14); return np.sin(2 * np.pi * np.cumsum(f) / R) * decay(s, k, .003)
def pluck(f, s, bright=.5, damp=.996):
    """A string, plucked (Karplus and Strong)."""
    n = int(R / f); buf = low(rng.uniform(-1, 1, n), 800 + bright * 7000); out = np.empty(int(R * s)); prev = 0.0
    whole = len(out) // n + 1; line = buf.copy(); parts = []
    for _ in range(whole): parts.append(line); line = damp * .5 * (line + np.roll(line, 1))
    return np.concatenate(parts)[:len(out)] * np.minimum(1, t(s)[:len(out)] / .001)
def bar(f, s, k=7): x = t(s); return (np.sin(2 * np.pi * f * x) * np.exp(-k * x) + .35 * np.sin(2 * np.pi * f * 3.93 * x) * np.exp(-k * 3 * x) + .1 * np.sin(2 * np.pi * f * 9.2 * x) * np.exp(-k * 7 * x)) * np.minimum(1, x / .0015)
def hz(n): return 440 * 2 ** ((n - 69) / 12)

def save(name, x, peak=.85, loop=False, quality=4):
    x = np.asarray(x, float); x = x / max(1e-9, np.abs(x).max()) * peak
    if not loop: n = min(len(x), 900); x[-n:] *= np.linspace(1, 0, n)
    raw = (np.clip(np.tanh(x * 1.05), -1, 1) * 32000).astype("<i2").tobytes(); path = OUT / f"{name}.ogg"
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(R), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", str(quality), "-map_metadata", "-1", str(path)], input=raw, check=True)
    print(f"{name:10} {len(x) / R:5.2f} s {path.stat().st_size // 1024:4} KB")

S = {}
S["throw"] = lambda: (band(noise(.13), 500, 2600) * np.sin(np.pi * np.minimum(1, t(.13) / .13)) ** 1.5 * .8, .5)
S["tap"] = lambda: (mix((0, band(noise(.05), 1800, 7000) * decay(.05, 90), .6), (0, glass(1900, .06, 60), .35), (0, boom(320, 160, .05, 60), .5)), .55)
S["clink"] = lambda: (mix((0, glass(2700, .2, 24), .6), (0, band(noise(.03), 3000, 9000) * decay(.03, 160), .5)), .5)
S["break"] = lambda: (mix((0, glass(1046, .34, 13), .75), (0, high(noise(.12), 2500) * decay(.12, 42), .5), (.004, grains(.26, 22, 2500, 8000, 5), .5), (0, boom(240, 110, .07, 40), .6)), .8)
S["split"] = lambda: (mix(*[(i * .035, bar(hz(84 + 4 * i), .16, 20), .6) for i in range(3)], (0, band(noise(.1), 900, 4000) * decay(.1, 30), .4)), .6)
S["snap"] = lambda: (room(mix((0, high(noise(.06), 900) * decay(.06, 70, .0003), 1.2), (0, boom(190, 60, .35, 11), 1.1), (.018, band(noise(.32), 300, 3800) * decay(.32, 13), .7), (.05, grains(.5, 50, 1500, 6500, 5), .6), (.09, high(noise(.05), 1400) * decay(.05, 80, .0003), .7)), .6, .3), .95)
def crash(size):
    s = .5 + size * .9
    return room(mix((0, boom(150 - 50 * size, 42 - 8 * size, s, 6.5 - 3 * size), 1.5), (0, low(noise(s), 900) * decay(s, 8 - 4 * size), 1.6), (.004, band(noise(s), 700, 5000) * decay(s, 11 - 5 * size), .55), (.02, grains(s, int(60 + 240 * size), 1200, 7500, 5), .75), (.05 + .05 * size, low(noise(s), 400) * decay(s, 6), .8)), .5 + size * .7, .28)
S["crashsmall"] = lambda: (crash(0), .7)
S["crash"] = lambda: (crash(.5), .9)
S["crashbig"] = lambda: (crash(1.0), .98)
S["blast"] = lambda: (room(mix((0, boom(210, 45, .55, 8), 1.5), (0, noise(.02), 1.2), (.002, low(noise(.6), 1800) * decay(.6, 9), 1.3), (.02, grains(.4, 40, 1500, 5000, 5), .4)), .6, .3), .95)
S["bolt"] = lambda: (mix((0, high(noise(.22) * (rng.random(int(R * .22)) > .55), 1500) * decay(.22, 20), .9), (0, np.sign(np.sin(2 * np.pi * np.cumsum(np.linspace(2200, 240, int(R * .16))) / R)) * decay(.16, 22), .35)), .55)
S["plus"] = lambda: (mix(*[(i * .06, bar(hz(n), .4, 9), .7) for i, n in enumerate((79, 83, 86, 91))]), .65)
S["fish"] = lambda: (mix((0, np.sin(2 * np.pi * np.cumsum(420 + 700 * t(.09) / .09) / R) * decay(.09, 18, .004), .8), (.07, np.sin(2 * np.pi * np.cumsum(620 + 900 * t(.1) / .1) / R) * decay(.1, 20, .004), .8)), .55)
def cry(f, s): x = t(s); w = 2 * np.pi * np.cumsum(f * (1.25 - .45 * x / s + .05 * np.sin(2 * np.pi * 38 * x))) / R; return (np.sign(np.sin(w)) * .35 + np.sin(w) + .5 * np.sin(2 * w)) * np.sin(np.pi * np.minimum(1, x / s)) ** .6
S["gull"] = lambda: (room(band(mix((0, cry(980, .17), .8), (.2, cry(1060, .2), 1), (.43, cry(900, .26), .7)), 600, 5200), .5, .25), .6)
S["land"] = lambda: (mix((0, low(noise(.09), 1500) * decay(.09, 45), 1), (0, boom(170, 90, .07, 45), .7)), .5)
S["thud"] = lambda: (room(mix((0, boom(130, 50, .4, 9), 1.3), (0, low(noise(.35), 1200) * decay(.35, 14), 1)), .4, .2), .85)
S["stomp"] = lambda: (room(mix((0, boom(120, 34, .9, 4.5), 1.6), (0, low(noise(.5), 700) * decay(.5, 9), 1.2), (.05, band(noise(1.1), 200, 5200) * np.sin(np.pi * t(1.1) / 1.1) ** 1.2 * np.linspace(.3, 1, int(R * 1.1)), .5), (.1, grains(1.1, 120, 1500, 7000, 5, lambda u: .4 + u), .5)), .9, .3), .98)
S["ready"] = lambda: (room(mix(*[(i * .07, pluck(hz(n), .8, .8), .6) for i, n in enumerate((62, 69, 74, 78))], (.21, bar(hz(90), .5, 8), .4)), .5, .2), .7)
S["grind"] = lambda: (room(mix((0, band(noise(.5) * (.6 + .4 * np.sin(2 * np.pi * 23 * t(.5))), 90, 700) * np.sin(np.pi * t(.5) / .5), 1.4), (0, grains(.5, 26, 600, 2600, 5), .4)), .4, .2), .7)
S["alarm"] = lambda: (mix(*[(i * .2, (np.sin(2 * np.pi * 392 * t(.16)) + .4 * np.sin(2 * np.pi * 784 * t(.16)) + .3 * np.sin(2 * np.pi * 415 * t(.16))) * decay(.16, 9, .008), .7) for i in range(2)]), .6)
S["crush"] = lambda: (room(mix((0, boom(110, 28, 1.6, 2.8), 1.7), (0, low(noise(1.6), 800) * decay(1.6, 3.2), 1.6), (.02, grains(1.4, 260, 800, 6000, 5), .6), (.25, low(noise(1), 300) * decay(1, 4), 1)), 1.1, .35), .98)
S["freed"] = lambda: (room(mix((0, high(noise(.05), 1200) * decay(.05, 80, .0003), .8), (0, boom(160, 50, .5, 8), .9), *[(.05 + i * .09, glass(hz(n), 1.2, 4), .4) for i, n in enumerate((74, 78, 81, 86))]), 1.0, .4), .9)
S["clear"] = lambda: (room(mix(*[(a, pluck(hz(n), 1.4, .8), .55) for a, n in ((0, 62), (0, 69), (.13, 66), (.26, 69), (.39, 74), (.39, 62), (.39, 78), (.65, 81), (.65, 74))], *[(a, bar(hz(n), .7, 6), .35) for a, n in ((0, 74), (.13, 78), (.26, 81), (.39, 86), (.65, 90))], (.39, boom(120, 60, .4, 9), .7), (0, boom(120, 60, .3, 12), .5)), .9, .28), .85)
S["over"] = lambda: (room(mix(*[(a, pluck(hz(n), 1.6, .35), .7) for a, n in ((0, 62), (.22, 60), (.44, 57), (.66, 50), (.66, 57))]), .9, .3), .75)
S["button"] = lambda: (mix((0, bar(hz(74), .1, 34), .8), (0, band(noise(.03), 900, 4000) * decay(.03, 140), .5)), .5)
S["card"] = lambda: (mix((0, band(noise(.09), 1200, 6000) * np.sin(np.pi * t(.09) / .09), .5), (.05, bar(hz(81), .2, 16), .5)), .5)
S["take"] = lambda: (room(mix(*[(i * .05, pluck(hz(n), .7, .9), .6) for i, n in enumerate((69, 74, 81))], (0, boom(170, 80, .2, 20), .8)), .4, .2), .7)
S["fuse"] = lambda: (room(mix(*[(i * .06, pluck(hz(n), 1.2, .9), .55) for i, n in enumerate((62, 66, 69, 74, 78, 81, 86))], (.36, boom(130, 45, .7, 6), 1.2), (.36, glass(hz(86), 1.2, 4), .4)), .9, .3), .9)
S["no"] = lambda: (mix((0, boom(170, 130, .1, 24), .8), (.09, boom(140, 105, .12, 22), .8)), .5)
S["aim"] = lambda: (mix((0, band(noise(.012), 1500, 5000) * decay(.012, 300, .0003), .6), (0, boom(900, 600, .012, 200), .4)), .4)
S["buy"] = lambda: (room(mix(*[(i * .05, bar(hz(n), .5, 8), .6) for i, n in enumerate((86, 91, 98))], (0, band(noise(.05), 3000, 9000) * decay(.05, 60), .3)), .4, .15), .65)

def music(calm):
    """The camp at dusk (calm) or the dig (not calm): a small band of plucked strings, wooden bars, bass and hand drum in D dorian, 16 bars that begin again without a seam."""
    global rng; rng = np.random.default_rng(12 if calm else 21); bpm = 84 if calm else 118; beat = 60 / bpm; bars = 16; total = int(R * beat * 4 * bars); out = np.zeros(total + R * 4)
    def at(b, x, g): i = max(0, int(b * beat * R)); out[i:i + len(x)] += x[:len(out) - i] * g
    chords = [(50, (62, 65, 69)), (48, (60, 64, 67)), (55, (59, 62, 67)), (50, (62, 65, 69)), (53, (60, 65, 69)), (48, (60, 64, 67)), (57, (60, 64, 69)), (57, (61, 64, 69))]
    tune = {0: (74, 1.5), 1.5: (77, .5), 2: (76, 1), 3: (72, 1), 4: (74, 2), 6: (69, 2), 8: (71, 1.5), 9.5: (74, .5), 10: (76, 1), 11: (74, 1), 12: (69, 3), 16: (77, 1.5), 17.5: (81, .5), 18: (79, 1), 19: (77, 1), 20: (76, 2), 22: (72, 2), 24: (74, 1), 25: (76, 1), 26: (77, 1), 27: (81, 1), 28: (81, 2.5), 30.5: (79, .5), 31: (76, 1)}
    for b in range(bars):
        root, notes = chords[b % 8]; o = b * 4
        if calm:
            for k, n in enumerate((notes[0], notes[1], notes[2], notes[1] + 12, notes[2], notes[1])): at(o + k * 2 / 3 + rng.uniform(-.01, .01), pluck(hz(n), 1.8, .35), .34 * rng.uniform(.8, 1))
            at(o, pluck(hz(root - 12), 2.6, .15, .998), .7)
            if b % 2 == 0: at(o + 2, boom(95, 60, .3, 12), .28)
        else:
            for k in range(8):
                hit = k in (0, 3, 6); at(o + k * .5 + rng.uniform(-.006, .006), pluck(hz(notes[(k * 2) % 3] + (12 if k % 4 == 3 else 0)), .7, .55, .99), (.36 if hit else .2))
                at(o + k * .5, high(noise(.04), 5000) * decay(.04, 90 if k % 2 else 60), .035 if k % 2 else .06)
            for k in (0, 1.5, 2.5): at(o + k, pluck(hz(root - 12), .9, .2, .995), .75)
            for k in (0, 2.5): at(o + k, boom(120, 50, .28, 14), .8)
            for k in (1, 3): at(o + k, mix((0, band(noise(.1), 500, 3200) * decay(.1, 34), .7), (0, boom(260, 180, .09, 30), .5)), .32)
            if b % 4 == 3:
                for k in (3.25, 3.5, 3.75): at(o + k, boom(170 + 40 * k, 100, .12, 26), .35)
    for lap in range(2):
        for b, (n, d) in tune.items():
            if calm and lap == 1 and b < 16: continue
            tone = bar(hz(n), 1.4, 3.2 if calm else 5); at(lap * 32 + b, tone, .2 if calm else .24)
            if not calm and lap == 1: at(lap * 32 + b, bar(hz(n - 12), .9, 6), .13)
    ir = low(noise(1.4) * np.exp(-3.6 * t(1.4)), 2600); ir /= np.sqrt((ir ** 2).sum()); wet = fftconvolve(out, ir)[:len(out)]; out = out + wet * (.2 if calm else .1)
    loop = out[:total].copy(); tail = out[total:]; loop[:len(tail)] += tail; return loop      # what rings past the end sounds over the beginning
S["camp"] = lambda: (music(True), .62, True, 3)
S["dig"] = lambda: (music(False), .62, True, 3)

if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for name in sys.argv[1:] or S: x, peak, *more = S[name](); save(name, x, peak, *more)
