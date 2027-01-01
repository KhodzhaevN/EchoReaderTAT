"""Linear pictures from the workshop to what the phone shows: a soft film curve, passes that add up by «screen»."""
import numpy as np, os
os.environ['OPENCV_IO_ENABLE_OPENEXR'] = '1'
import bpy
from PIL import Image
def load(path):
    im = bpy.data.images.load(path, check_existing=False); im.colorspace_settings.name = 'Non-Color'; w, h = im.size
    a = np.empty(w * h * 4, np.float32); im.pixels.foreach_get(a); bpy.data.images.remove(im)
    return a.reshape(h, w, 4)[::-1].copy()
def film(x, white=4.0, toe=0.0):
    """Filmic curve (Hable-like shoulder) then sRGB."""
    x = np.maximum(x, 0); A, B, C, D, E, F = .22, .30, .10, .20, .01, .30
    f = lambda v: ((v * (A * v + C * B) + D * E) / (v * (A * v + B) + D * F)) - E / F
    y = f(x * 2.0) / f(np.float32(white)); y = np.clip(y, 0, 1)
    return np.where(y <= 0.0031308, y * 12.92, 1.055 * np.power(np.maximum(y, 1e-8), 1 / 2.4) - 0.055)
def over(base, full):
    """The layer that, laid by «screen» over [base], gives [full]."""
    return np.clip(1 - (1 - full) / np.maximum(1 - base, 1e-3), 0, 1)
def screen(a, b): return 1 - (1 - a) * (1 - b)
def save(path, rgb, alpha=None, q=82):
    a = (np.clip(rgb, 0, 1) * 255 + 0.5).astype(np.uint8)
    if alpha is not None: a = np.dstack([a, (np.clip(alpha, 0, 1) * 255 + 0.5).astype(np.uint8)])
    im = Image.fromarray(a); im.save(path, quality=q, method=6) if path.endswith('.webp') else im.save(path); return os.path.getsize(path)
