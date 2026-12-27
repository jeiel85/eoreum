"""Makes the dabs of paint that buttons and panels are made of (assets/gfx/bar.png, slab.png) and the name of the game cut out of ice (logo.png)."""
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import distance_transform_edt, gaussian_filter
ROOT = Path(__file__).resolve().parent.parent; OUT = ROOT / "assets/gfx"; rng = np.random.default_rng(4)
def field(h, w, sy, sx): a = gaussian_filter(rng.standard_normal((h, w)), (sy, sx), mode="wrap"); a -= a.min(); return a / a.max()
def dab(name, w, h, cut, rough):
    """A filled block laid on with a wide brush: streaks along it, its ends and rims a little dry. White, to be tinted."""
    yy, xx = np.mgrid[0:h, 0:w].astype(float); dx = np.minimum(xx, w - 1 - xx); dy = np.minimum(yy, h - 1 - yy); edge = np.minimum(dx, dy) - np.maximum(0, cut - dx - dy) * .7
    edge = edge + (field(h, w, 6, 9) - .5) * rough + (field(h, w, 1.2, 14) - .5) * rough * 1.1; a = np.clip(edge / 2.2 - .5, 0, 1)
    streak = .55 * field(h, w, 1.6, 60) + .45 * field(h, w, 5, 90); tone = .86 + .14 * np.clip((streak - .3) / .4, 0, 1); rim = np.clip(1 - (edge - 3) / 7, 0, 1) * (yy < h / 2); tone = np.clip(tone + rim * .12, 0, 1)
    Image.fromarray((np.dstack([tone, tone, tone, a]) * 255).astype(np.uint8), "RGBA").save(OUT / f"{name}.png", optimize=True)
dab("bar", 640, 150, 16, 13); dab("slab", 640, 800, 22, 14)

# The name: heavy letters, lit from the upper left like the ice of the game, snow lying on them, a crack through '깨'.
W, H = 1000, 620; font = ImageFont.truetype(str(ROOT / "assets/fonts/title.ttf"), 330); m = Image.new("L", (W, H), 0); d = ImageDraw.Draw(m)
def word(s, cx, cy, turn):
    b = font.getbbox(s); t = Image.new("L", (b[2] - b[0] + 60, b[3] - b[1] + 60), 0); ImageDraw.Draw(t).text((30 - b[0], 30 - b[1]), s, 255, font); t = t.rotate(turn, Image.BICUBIC, expand=True); m.paste(255, (int(cx - t.width / 2), int(cy - t.height / 2)), t)
word("얼음", 430, 175, 4); word("깨기", 575, 435, -2)
mask = np.asarray(m) > 127; facet = np.asarray(Image.open(OUT / "facet.png")).astype(float) / 255; yy, xx = np.mgrid[0:H, 0:W]
f = facet[(yy * 1.3).astype(int) % 512, (xx * 1.3).astype(int) % 512]; wob = (field(H, W, 5, 5) - .5) * 7
inside = distance_transform_edt(mask) + wob; ok = mask & (inside > 1.5); dist = distance_transform_edt(ok); gy, gx = np.gradient(gaussian_filter(dist, 2.2)); lit = -(gx * -.55 + gy * -.83)
DARK, TEAL, SEA, PALE, SNOW = [np.array(c, float) for c in ((14, 59, 67), (61, 121, 124), (127, 182, 180), (220, 235, 230), (246, 247, 240))]
def lay(a, b, k): return a + (b - a) * np.clip(k, 0, 1)[..., None]
tone = f[..., 0] * .7 + f[..., 1] * .3; col = lay(np.broadcast_to(SEA, (H, W, 3)), PALE, (tone - .28) / .3); col = lay(col, SNOW, (tone - .72) / .15)
rim = np.clip(1 - (dist + (f[..., 1] - .5) * 8 - 9) / 5, 0, 1); col = lay(col, SNOW, rim * np.clip(-lit * 2, 0, 1)); col = lay(col, TEAL, rim * np.clip(lit * 2, 0, 1) * .95)
up = np.zeros((H, W)); run = np.full(W, 99.0)
for y in range(H): run = np.where(ok[y], np.where(run >= 99, 0, run + 1), 99); run = np.where(ok[y], np.minimum(run, 98), 99); up[y] = run
snow = 15 + (field(H, W, 9, 9) - .5) * 34; col = lay(col, SNOW, (snow - up) / 3 * ok)
line = np.zeros((H, W)); pts = [(470, 300), (505, 372), (478, 420), (528, 478), (505, 575)]; im = Image.new("L", (W, H), 0); q = ImageDraw.Draw(im); q.line(pts, 255, 11, "curve"); q.line([(528, 478), (580, 505), (598, 552)], 255, 7); q.line([(505, 372), (560, 345)], 255, 6); line = np.asarray(im.rotate(0)) / 255. ; col = lay(col, DARK, line * .95)
a = np.clip(dist / 1.6, 0, 1) * ok; depth = np.zeros((H, W))
for k in range(1, 20): depth = np.maximum(depth, np.roll(np.roll(a, k, 0), int(k * .55), 1))
body = np.dstack([np.broadcast_to(DARK, (H, W, 3)), depth * 255]); top = lay(body[..., :3], col, a) if False else body[..., :3] * (1 - a[..., None]) + col * a[..., None]
Image.fromarray(np.dstack([top, np.maximum(depth, a) * 255]).clip(0, 255).astype(np.uint8), "RGBA").crop((40, 0, 960, 620)).save(OUT / "logo.png", optimize=True)
print({p.name: p.stat().st_size // 1024 for p in OUT.glob("*.png") if p.stem in ("bar", "slab", "logo")})
