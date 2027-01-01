"""The launcher icon from out/ICON.exr: night stone behind, the book with its light before it, a one-colour sign for the themes of the system."""
import sys, os, json; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import tone, numpy as np
from PIL import Image, ImageDraw, ImageFilter
OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'); N = 1080
a = tone.load(os.path.abspath('out/ICON.exr')); al = np.clip(a[..., 3], 0, 1); lin = a[..., :3]
def blur(x, r): return np.asarray(Image.fromarray(np.clip(x * 255, 0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(r)), np.float32) / 255
book = tone.film(lin / np.maximum(al, 1e-3)[..., None] * (al[..., None] > 0), 4.0)
# what shines: the first page; its light goes out as a near glow and a far one
J = json.load(open('out/ICON.json')); px = lambda pts: [(x * N, y * N) for x, y in pts]
hot = np.clip((lin.max(axis=2) - 1.0) / 1.2, 0, 1) * al; pg = Image.new('L', (N, N)); ImageDraw.Draw(pg).polygon(px(J['page']), fill=255); hot = hot * (blur(np.asarray(pg, np.float32) / 255, 3) > .2)
near, far = blur(hot, 16), blur(hot, 64); wide = blur(hot, 130)
gold = np.array([1.0, .74, .30]); amber = np.array([1.0, .52, .14])
rgb = tone.screen(np.clip(book, 0, 1), np.clip(near[..., None] * gold * .55 + far[..., None] * amber * .50, 0, 1))
ga = np.clip(near * .85 + far * 1.15 + wide * .55, 0, 1); gc = np.clip((near[..., None] * gold * .85 + far[..., None] * amber * 1.15 + wide[..., None] * amber * .55) / np.maximum(ga, 1e-3)[..., None], 0, 1)
A = al + ga * (1 - al); C = (rgb * al[..., None] + gc * (ga * (1 - al))[..., None]) / np.maximum(A, 1e-3)[..., None]
fore = Image.fromarray((np.dstack([C, A]).clip(0, 1) * 255 + .5).astype(np.uint8))
# the wall behind: night blue, the joints of the stones barely seen, warm where the light falls
yy, xx = np.mgrid[0:N, 0:N] / N; d = np.hypot(xx - .42, yy - .36); k = np.clip(1 - d / .86, 0, 1)[..., None]; base = np.array([.045, .050, .095]) * (1 - k) + np.array([.150, .170, .300]) * k
g = blur(np.random.default_rng(7).random((N, N)).astype(np.float32), 5); g = (g - g.mean()) / g.std()
H = N / 7.2; row = np.floor(yy * N / H); joint = np.zeros((N, N), np.float32); fy = (yy * N / H) % 1; L = N / 3.6; fx = ((xx * N + (row % 2) * L / 2 + 31) / L) % 1
ed = np.minimum(np.minimum(fy, 1 - fy) * H, np.minimum(fx, 1 - fx) * L); joint = np.clip(1 - ed / 7, 0, 1); joint = blur(joint, 1.6); tint = (np.sin(row * 12.9 + np.floor((xx * N + (row % 2) * L / 2 + 31) / L) * 78.2) * 43758.5) % 1
wall = base * (1 + .035 * g[..., None]) * (.90 + .20 * tint[..., None]) * (1 - .42 * joint[..., None]); warm = blur(hot, 190)[..., None]
wall = tone.screen(np.clip(wall, 0, 1), np.clip(warm * np.array([1.0, .50, .16]) * .9, 0, 1)); back = Image.fromarray((wall.clip(0, 1) * 255 + .5).astype(np.uint8))
# one colour: the cover with a flame cut out of it, the lit page, the edge of the back board
S = 4; m = Image.new('L', (N * S, N * S)); dr = ImageDraw.Draw(m); q = lambda pts: [(x * N * S, y * N * S) for x, y in pts]
def grow(pts, s): cx = sum(p[0] for p in pts) / len(pts); cy = sum(p[1] for p in pts) / len(pts); return [(cx + (x - cx) * s, cy + (y - cy) * s) for x, y in pts]
dr.polygon(q(J['back']), fill=120); dr.polygon(q(grow(J['page'], 1.06)), fill=0); dr.polygon(q(J['page']), fill=255); c = J['cover']; dr.polygon(q([(c[0][0] - .004, c[0][1] + .01), (c[1][0] + .016, c[1][1] + .016), (c[2][0] + .016, c[2][1] - .016), (c[3][0] - .004, c[3][1] - .01)]), fill=0); dr.polygon(q(c), fill=255); dr.polygon(q(grow(J['flame'], 1.22)), fill=0); dr.polygon(q(grow(J['heart'], 1.15)), fill=255)
m = m.filter(ImageFilter.MedianFilter(9)).resize((N, N), Image.LANCZOS); mono = Image.merge('RGBA', [Image.new('L', (N, N), 255)] * 3 + [m])
full = back.convert('RGBA'); full.alpha_composite(fore); v = round(N * 18 / 108); crop = full.crop((v, v, N - v, N - v))
def mask(n, r): i = Image.new('L', (n * 4, n * 4)); ImageDraw.Draw(i).rounded_rectangle((0, 0, n * 4 - 1, n * 4 - 1), r * n * 4, fill=255); return i.resize((n, n), Image.LANCZOS)
def sign(n, r): i = crop.resize((n, n), Image.LANCZOS); i.putalpha(mask(n, r)); return i
total = 0
for dpi, big, small in (('mdpi', 108, 48), ('hdpi', 162, 72), ('xhdpi', 216, 96), ('xxhdpi', 324, 144), ('xxxhdpi', 432, 192)):
    p = OUT + '/app/src/main/res/mipmap-' + dpi + '/ic_launcher'
    for name, i in (('', sign(small, .23)), ('_round', sign(small, .5)), ('_foreground', fore.resize((big, big), Image.LANCZOS)), ('_monochrome', mono.resize((big, big), Image.LANCZOS)), ('_background', back.resize((big, big), Image.LANCZOS))): i.save(p + name + '.png', optimize=True); total += os.path.getsize(p + name + '.png')
store = crop.resize((512, 512), Image.LANCZOS).convert('RGB'); store.save(OUT + '/fastlane/metadata/android/en-US/images/icon.png', optimize=True); print('значок: %d КБ' % (total // 1024))
