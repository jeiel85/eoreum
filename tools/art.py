"""Turns the painted pictures in art/new/ into the game's pictures in assets/gfx/.

python tools/art.py [--sheet preview.jpg]
Things are painted on flat magenta: that is taken away, with its tint in the soft edges. A sheet holds six things in 3 columns and 2 rows; each is cut to itself.
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image
from scipy.ndimage import label
ROOT = Path(__file__).resolve().parent.parent; ART = ROOT / "art/new"; OUT = ROOT / "assets/gfx"; made = []

def clear(name):
    rgb = np.asarray(Image.open(ART / f"{name}.png").convert("RGB")).astype(np.float32); ground = np.median(np.concatenate([rgb[:6].reshape(-1, 3), rgb[-6:].reshape(-1, 3), rgb[:, :4].reshape(-1, 3)]) if name != "ledge" else rgb[:6].reshape(-1, 3), axis=0)
    # How magenta a place is: red and blue both well over green. Nothing painted has that.
    pink = np.clip((np.minimum(rgb[..., 0], rgb[..., 2]) - rgb[..., 1]) / max(1.0, min(ground[0], ground[2]) - ground[1]), 0, 1); a = 1 - np.clip((pink - .06) / .72, 0, 1)
    out = np.clip((rgb - (1 - a[..., None]) * ground) / np.maximum(a[..., None], .08), 0, 255)
    spill = np.maximum(0, np.minimum(out[..., 0], out[..., 2]) - out[..., 1]); out[..., 0] -= spill; out[..., 2] -= spill
    a[a < .05] = 0; return np.dstack([out, a * 255]).astype(np.uint8)
def save(im, name, quality=90):
    im.save(OUT / f"{name}.png", optimize=True); made.append((name, im.size, (OUT / f"{name}.png").stat().st_size // 1024))
def six(sheet, names, longest, same=False):
    """The six things of a sheet. With `same`, all are made smaller by one measure (poses of one figure), else each to its longest side."""
    px = clear(sheet); h, w = px.shape[:2]; solid = px[..., 3] > 40; marks, n = label(solid)
    sizes = np.bincount(marks.ravel()); ys, xs = np.indices(solid.shape); cut = []
    middle = {k: (xs[marks == k].mean(), ys[marks == k].mean()) for k in range(1, n + 1) if sizes[k] > 60}
    for k in range(6):
        mine = [m for m, (x, y) in middle.items() if int(x * 3 / w) == k % 3 and int(y * 2 / h) == k // 3]; keep = np.isin(marks, mine); q = px.copy(); q[~keep] = 0
        yy, xx = np.where(keep); cut.append(Image.fromarray(q, "RGBA").crop((int(xx.min()) - 2, int(yy.min()) - 2, int(xx.max()) + 3, int(yy.max()) + 3)))
    one = longest / max(max(c.size) for c in cut)
    for c, name in zip(cut, names): f = one if same else longest / max(c.size); save(c.resize((max(1, round(c.width * f)), max(1, round(c.height * f))), Image.LANCZOS), name)

want = set(a for a in sys.argv[1:] if not a.startswith("--") and "." not in a)
def have(n): return (ART / f"{n}.png").exists() and (not want or n in want)
if have("back"): save(Image.open(ART / "back.png").convert("RGB").resize((1024, 1536), Image.LANCZOS), "back")
if have("title"): save(Image.open(ART / "title.png").convert("RGB"), "title")
if have("ledge"):
    p = clear("ledge"); rows = np.where((p[..., 3] > 40).mean(axis=1) > .001)[0]; im = Image.fromarray(p[rows[0]:], "RGBA"); full = np.where((p[..., 3] > 128).mean(axis=1) > .97)[0][0] - rows[0]
    print("ledge: snow begins at", round(full / im.height, 3), "of its height"); save(im, "ledge")
if have("poses"): six("poses", [f"pose{k}" for k in range(6)], 512, same=True)
for n, sheet in enumerate(("finds1", "finds2", "finds3")):
    if have(sheet): six(sheet, [f"find{n * 6 + k}" for k in range(6)], 420)
for n, sheet in enumerate(("cards1", "cards2")):
    if have(sheet): six(sheet, [f"card{n * 6 + k}" for k in range(6)], 300)
if have("items"): six("items", [f"item{k}" for k in range(6)], 150)
if have("gull"):
    six("gull", [f"gull{k}" for k in range(6)], 320, same=True)
    # The three strokes of its wings: on sheets of one size, the bag in the same place on each, or the bird would jump.
    three = [Image.open(OUT / f"gull{k}.png").convert("RGBA") for k in range(3)]; bags = []
    for im in three: a = np.asarray(im)[..., 3] > 40; bags.append(int(np.where(a[int(im.height * .86):])[1].mean()))
    left = max(bags); right = max(im.width - b for im, b in zip(three, bags)); high = max(im.height for im in three)
    for k, (im, b) in enumerate(zip(three, bags)): s = Image.new("RGBA", (left + right, high)); s.paste(im, (left - b, high - im.height)); save(s, f"gull{k}")
    # On the picture of the hit bird the bag is falling already: it goes, for the game draws the falling one (gull4) by itself.
    q = np.asarray(Image.open(OUT / "gull3.png").convert("RGBA")).copy(); marks, n = label(q[..., 3] > 8, np.ones((3, 3)))
    for m in range(2, n + 1):
        if (marks == m).sum() > 1500 and np.where(marks == m)[0].min() > 200: q[marks == m] = 0
    save(Image.fromarray(q, "RGBA"), "gull3")
if have("fusions"): six("fusions", [f"fusion{k}" for k in range(6)], 300)
print("\n".join(f"{n} {s} {k} KB" for n, s, k in made))
if "--sheet" in sys.argv:
    W = 1500; board = Image.new("RGB", (W, 1500), (61, 121, 124)); x = y = row = 0
    for n, _, _ in made:
        im = Image.open(OUT / f"{n}.png").convert("RGBA"); im.thumbnail((240, 240))
        if x + im.width > W: x = 0; y += row; row = 0
        board.paste(im, (x, y), im); x += im.width + 8; row = max(row, im.height + 8)
    board.crop((0, 0, W, y + row)).save(sys.argv[sys.argv.index("--sheet") + 1], quality=88)
