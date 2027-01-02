"""Everything the workshop has finished, put into the app's assets/art."""
import sys; sys.path.insert(0, __import__('os').path.dirname(__import__('os').path.abspath(__file__)))
import numpy as np, glob, os
from tone import *
from scipy.ndimage import gaussian_filter, zoom
from PIL import Image
D = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'app', 'src', 'main', 'assets', 'art'); O = 'out/'
def bloom(x, r=16, k=0.10):
    y = (x * np.array([0.30, 0.55, 0.15])).sum(-1, keepdims=True); b = x * np.clip(y - 1.0, 0, 3) / np.maximum(y, 1e-4); g = b.mean(-1, keepdims=True); b = b * 0.55 + g * 0.45
    return x + k * np.stack([gaussian_filter(b[..., i], r) for i in range(3)], -1) * 5
def sat(rgb, s): g = rgb.mean(-1, keepdims=True); return np.clip(g + (rgb - g) * s, 0, 1)
def room(src, name, moon=1.55, torch=2.1, day=0.8, q=82):
    have = {k: load('%s%s_%s.exr' % (O, src, k)) for k in ('moon', 'torch', 'torchB', 'day') if os.path.exists('%s%s_%s.exr' % (O, src, k))}
    if len(have) < 4: print(name, 'ещё не готово:', sorted(have)); return
    al = np.clip(have['moon'][..., 3], 0, 1); m = have['moon'][..., :3] * moon; night = sat(film(bloom(m)), 1.06); n = save('%s/%s_night.webp' % (D, name), night, al, q)
    for k, x in (('torch', 'a'), ('torchB', 'b')): n += save('%s/%s_fire_%s.webp' % (D, name, x), over(night, sat(film(bloom(m + have[k][..., :3] * torch)), 1.04)) * al[..., None], None, q - 6)
    n += save('%s/%s_day.webp' % (D, name), sat(film(bloom(have['day'][..., :3] * day, 20, 0.08)), 1.05), al, q); print(name, n // 1024, 'КБ', al.shape)
def one(src, name, e=1.6, q=84, size=None, gray=False):
    p = '%s%s.exr' % (O, src)
    if not os.path.exists(p): print(name, 'нет'); return
    a = load(p); rgb = film(a[..., :3] * e); al = np.clip(a[..., 3], 0, 1)
    if gray: rgb = np.repeat(rgb.mean(-1, keepdims=True), 3, -1)
    im = Image.fromarray((np.dstack([np.clip(rgb, 0, 1), al]) * 255 + .5).astype(np.uint8))
    if size: im = im.resize(size, Image.LANCZOS)
    f = '%s/%s.webp' % (D, name); os.makedirs(os.path.dirname(f), exist_ok=True); im.save(f, quality=q, method=6, alpha_quality=90); return os.path.getsize(f)
def leaves(src, e, w=400, h=1300):
    """Both leaves of the door in one picture: the right one is the left one in a mirror, so nothing has to be turned over on the phone."""
    p = '%s%s.exr' % (O, src)
    if not os.path.exists(p): print(src, 'нет'); return
    a = load(p); al = np.clip(a[..., 3:], 0, 1); m = np.concatenate([np.clip(film(a[..., :3] * e), 0, 1) * al, al], -1)
    m = np.dstack([np.asarray(Image.fromarray(m[..., i].astype(np.float32)).resize((w, h), Image.LANCZOS)) for i in range(4)]).clip(0, 1); al = m[..., 3:]; m[..., :3] = np.where(al > 1e-3, m[..., :3] / np.maximum(al, 1e-3), 0).clip(0, 1)
    f = D + '/door_leaves.webp'; Image.fromarray((np.concatenate([m, m[:, ::-1]], 1) * 255 + .5).astype(np.uint8)).save(f, quality=88, method=6, alpha_quality=95); return os.path.getsize(f)
if __name__ == '__main__':
    what = sys.argv[1:] or ['rooms', 'door', 'medals', 'chest']
    if 'rooms' in what: room('H1', 'hall'); room('DESK', 'desk', day=0.9); room('TOWER', 'tower', moon=1.5, torch=2.0, day=1.7); room('HEARTH', 'hearth', moon=1.5, torch=1.35, day=1.0); room('NICHE', 'niche', moon=1.25, torch=2.2, day=1.0); room('CAT', 'cat')
    if 'door' in what: print('дверь', leaves('LEAF', 1.9), one('WALL', 'door_wall', 1.9, 80))
    if 'chest' in what:
        fr = [f for f in (O + 'CHEST_%d.exr' % i for i in range(10)) if os.path.exists(f)]
        if len(fr) == 10:
            W, H = 540, 480; sh = Image.new('RGBA', (W * 5, H * 2))
            for i, f in enumerate(fr): a = load(f); im = Image.fromarray((np.dstack([np.clip(film(bloom(a[..., :3] * 1.9, 10)), 0, 1), np.clip(a[..., 3], 0, 1)]) * 255 + .5).astype(np.uint8)).resize((W, H), Image.LANCZOS); sh.paste(im, ((i % 5) * W, (i // 5) * H))
            sh.save(D + '/chest.webp', quality=82, method=6); print('сундук', os.path.getsize(D + '/chest.webp') // 1024, 'КБ')
        else: print('сундук: кадров', len(fr))
    if 'medals' in what:
        n = 0; k = 0
        for f in sorted(glob.glob(O + 'medal/*.exr')):
            b = os.path.basename(f)[:-4]; s = one('medal/' + b, 'medal/' + b.lower(), 1.5, 86, (320, 320), b.startswith('FACE')); n += s or 0; k += 1
        print('медали', k, n // 1024, 'КБ')
