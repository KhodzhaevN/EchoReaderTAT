"""The torch's fire, drawn: tongues on swaying spines, torn by rising noise. Everything turns whole circles in N frames, so the sheet loops."""
import numpy as np, sys
from scipy.ndimage import gaussian_filter, map_coordinates, zoom
from PIL import Image
sys.path.insert(0, __import__('os').path.dirname(__import__('os').path.abspath(__file__)))
W, H = 176, 264
def tile(seed, size, blur, anis=1.0):
    r = np.random.default_rng(seed).normal(size=(size, size)); g = gaussian_filter(r, (blur * anis, blur), mode='wrap'); g -= g.min(); return g / g.max()
S = 256
n1 = tile(1, S, 15, 1.5); n2 = tile(2, S, 7, 1.7); n3 = tile(3, S, 3.4, 1.8)
def smp(n, x, y): return map_coordinates(n, [(y % 1) * S, (x % 1) * S], order=1, mode='grid-wrap')
yy, xx = np.mgrid[0:H, 0:W]
X = (xx + .5 - W / 2) / (H * 0.80); Y = (H * 0.93 - yy - .5) / (H * 0.80)      # 0 at the root, 1 at the tip of a usual flame; X in the same measure
TAU = 2 * np.pi
# x of the root, height, width, sway, phase, whole turns, own breath
TONGUES = [(0.0, 1.00, .205, .070, 0.0, 2, .07), (-.085, .66, .135, .060, 1.9, 3, .12), (.090, .72, .130, .060, 4.0, 2, .12), (-.02, .84, .150, .085, 3.1, 3, .10), (.04, .52, .150, .045, 5.2, 4, .10)]
def field(t):
    """[t] 0..1, one loop."""
    F = np.zeros((H, W))
    wob = (smp(n1, X * 0.9 + .3, -Y * 0.55 + t * 1.0) - .5)
    for (x0, h, w, a, ph, m, br) in TONGUES:
        hh = h * (1 + br * np.sin(TAU * (m * t) + ph) + br * .6 * np.sin(TAU * ((m + 1) * t) + ph * 2.3))
        s = np.clip(Y / hh, 0, 1.2)
        spine = x0 * (1 - .55 * s) + a * s ** 1.25 * np.sin(TAU * (1.05 * s - m * t) + ph) + wob * .22 * s
        wd = w * np.clip(s + .03, 0, 1) ** .42 * np.clip(1 - s, 0, 1) ** .78 * 1.55
        d = np.abs(X - spine) / np.maximum(wd, 1e-3); f = np.clip(1 - d ** 1.9, 0, 1) * (1 - .50 * np.clip(s, 0, 1) ** 1.2); f[(Y < -.02) | (s >= 1)] = 0
        F = np.maximum(F, f) + .22 * np.minimum(F, f)
    # rising noise tears the edges, more toward the top
    k = np.clip(Y, 0, 1)
    tear = (smp(n2, X * 1.35, -Y * .75 + t * 2.0) * .6 + smp(n3, X * 1.5 + .37, -Y * .85 + t * 3.0) * .4)
    F = F - (.16 + .62 * k) * np.clip(tear - .30, 0, 1) * 1.15
    # the root melts into the cloth
    F *= np.clip((Y + .045 - X * X * 2.2) / .11, 0, 1) ** .8
    # inside it is not even: darker veils go up, the heart is above the root
    veil = smp(n1, X * 1.8 + .6, -Y * 1.1 + t * 2.0) * .5 + smp(n2, X * 1.2 + .1, -Y * .9 + t * 2.0) * .5
    F = F * (.80 + .42 * veil) * (.70 + .42 * np.exp(-((Y - .30) / .30) ** 2))
    return np.clip(F * .86, 0, 1.2)
def color(t):
    t = np.clip(t, 0, 1.08); p = [0, .06, .17, .34, .54, .78, 1.08]
    return np.stack([np.interp(t, p, [0, .46, .88, 1.0, 1.0, 1.0, 1.0]), np.interp(t, p, [0, .10, .25, .44, .63, .82, .96]), np.interp(t, p, [0, .02, .03, .06, .14, .36, .76])], -1)
def frames(N):
    out = []
    for i in range(N):
        f = gaussian_filter(field(i / N), .9); out.append(f)
    return np.array(out)
def sheet(N, cols, path, k=1.0):
    """All the frames in one picture, colour and cover apart: it must be seen over a bright wall too."""
    fr = frames(N); rows = (N + cols - 1) // cols; w, h = int(W * k), int(H * k); A = np.zeros((rows * h, cols * w, 4))
    for i, f in enumerate(fr):
        g = zoom(f, (h / H, w / W), order=1) if k != 1 else f; c = np.clip(color(g), 0, 1); a = np.clip(g / .30, 0, 1); a = a * a * (3 - 2 * a)
        y, x = (i // cols) * h, (i % cols) * w; A[y:y + h, x:x + w, :3] = np.where(a[..., None] > 1e-3, np.clip(c / np.maximum(a[..., None], .35), 0, 1), [1, .35, .05]); A[y:y + h, x:x + w, 3] = a
    Image.fromarray((A * 255 + .5).astype(np.uint8)).save(path, quality=80, method=6, alpha_quality=80, exact=False)
    import os; lum = fr.mean((1, 2)); print('лист', A.shape, os.path.getsize(path), 'байт; свет', ','.join(str(int(round(x))) for x in lum / lum.max() * 100))
if __name__ == '__main__':
    N = int(sys.argv[1]); fr = frames(N); np.save('out/flame2.npy', fr.astype(np.float32))
    lum = fr.mean((1, 2)); print('свет по кадрам', (lum / lum.mean()).round(2).tolist())
    pick = [int(i * N / 10) for i in range(10)]; row = np.concatenate([color(fr[i]) for i in pick], 1); Image.fromarray((np.clip(row, 0, 1) * 255).astype(np.uint8)).save('/tmp/fl.png')
    if len(sys.argv) > 2: sheet(N, 8, sys.argv[2])
