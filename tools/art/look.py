"""A quick look at a room in its three lights, side by side."""
import sys; sys.path.insert(0, __import__('os').path.dirname(__import__('os').path.abspath(__file__)))
import numpy as np; from tone import *; from PIL import Image
src = sys.argv[1]; L = {k: load('%s_%s.exr' % (src, k)) for k in sys.argv[2].split(',')}; h, w = next(iter(L.values())).shape[:2]
def sky(a, b): t = np.linspace(0, 1, h)[:, None, None]; return np.broadcast_to((1 - t) * np.array(a) + t * np.array(b), (h, w, 3))
al = next(iter(L.values()))[..., 3:4]; E = dict(moon=1.55, torch=2.1, day=0.8)
for a in sys.argv[3:]: k, v = a.split('='); E[k] = float(v)
n = (0.05, 0.09, 0.22), (0.16, 0.24, 0.42); r = []
if 'moon' in L: r.append(film(L['moon'][..., :3] * E['moon']) + (1 - al) * sky(*n))
if 'torch' in L: r.append(film(L['moon'][..., :3] * E['moon'] + L['torch'][..., :3] * E['torch']) + (1 - al) * sky(*n))
if 'day' in L: r.append(film(L['day'][..., :3] * E['day']) + (1 - al) * sky((0.55, 0.75, 0.95), (0.85, 0.92, 0.97)))
im = np.concatenate([np.clip(x, 0, 1) for x in r], 1); k = max(1.0, 1000 / h) if len(r) < 3 else max(1, 620 / h); Image.fromarray((im * 255).astype(np.uint8)).resize((int(im.shape[1] * k), int(im.shape[0] * k)), Image.LANCZOS).save('/tmp/mix.png'); print(im.shape)
