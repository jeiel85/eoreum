"""Makes assets/gfx/facet.png, the tile that the ice shader (assets/shaders/ice.frag) reads: R the shade of a chiselled face, G dry brush streaks, B soft noise, A how far a place is from a crack line."""
from pathlib import Path
import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter
N = 512; rng = np.random.default_rng(85); yy, xx = np.mgrid[0:N, 0:N] / N

def soft(sigma, stretch=1.0):
    a = gaussian_filter(rng.standard_normal((N, N)), (sigma, sigma * stretch), mode="wrap"); a -= a.min(); return a / a.max()
def cells(count, warp=0.0, squash=1.0):
    """For every place: the nearest of some scattered points, and how much further the second nearest is. The tile repeats."""
    pts = rng.random((count, 2)); x = xx + (soft(22) - .5) * warp; y = yy + (soft(22) - .5) * warp
    near = np.full((N, N), 9.0); second = near.copy(); who = np.zeros((N, N), int)
    for i, (px, py) in enumerate(pts):
        dx = np.abs(x - px) % 1; dx = np.minimum(dx, 1 - dx); dy = np.abs(y - py) % 1; dy = np.minimum(dy, 1 - dy); d = np.hypot(dx, dy * squash)
        closer = d < near; second = np.where(closer, near, np.minimum(second, d)); who = np.where(closer, i, who); near = np.where(closer, d, near)
    return who, second - near

who, rim = cells(46, .05, .8); shade = rng.random(46)[who]
# Each face runs a little from light to dark, as if cut with one stroke; a thin light line where two meet.
lean = ((xx * 7 + yy * 5 + rng.random(46)[who]) % 1) * .18; face = np.clip(shade * .78 + lean + (rim < .006) * .25, 0, 1)
streak = .6 * soft(1.2, 9) + .4 * soft(3); streak = (streak - streak.min()) / np.ptp(streak)
_, far = cells(30, .12); _, fine = cells(90, .1)
crack = np.clip(np.minimum(far * 9, fine * 12 + .28) + (soft(26) - .5) * .5, 0, 1)
out = np.dstack([face, streak, soft(9), crack]); Image.fromarray((out * 255).astype(np.uint8), "RGBA").save(Path(__file__).resolve().parent.parent / "assets/gfx/facet.png", optimize=True)
