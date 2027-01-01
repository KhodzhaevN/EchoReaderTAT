"""Шапка README: зал в широкую картинку, огонь, луна и название."""
import sys, os; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from tone import *
from pack_all import bloom, sat
from PIL import Image, ImageDraw, ImageFont, ImageFilter
R = sys.argv[1]; m = load('out/WIDE_moon.exr'); t = load('out/WIDE_torch.exr'); al = np.clip(m[..., 3:4], 0, 1); h, w = m.shape[:2]
k = np.linspace(0, 1, h)[:, None, None]; sky = (1 - k) * np.array([.05, .08, .20]) + k * np.array([.13, .21, .39]); rgb = sat(film(bloom(m[..., :3] * 1.55 + t[..., :3] * 2.1)), 1.05)
yy, xx = np.mgrid[0:h, 0:w]; mx, my, mr = w * .512, h * .20, h * .038; d = np.hypot(xx - mx, yy - my); sky = sky + np.exp(-(d / (mr * 2.6)) ** 2)[..., None] * np.array([.18, .24, .36]); moon = np.clip((mr - d) * .7, 0, 1)[..., None]; sky = sky * (1 - moon) + moon * np.array([.96, .95, .90])
rs = np.random.default_rng(5)
for _ in range(60): x, y = int(rs.uniform(w * .40, w * .60)), int(rs.uniform(0, h * .5)); sky[y:y + 2, x:x + 2] += .5 * rs.random()
im = np.clip(rgb * al + sky * (1 - al), 0, 1)
# слева темнее: там название
sh = np.clip((xx / w - .02) / .50, 0, 1)[..., None]; im = im * (.24 + .76 * sh ** 1.25); p = Image.fromarray((im * 255).astype(np.uint8))
fx, fy = float(sys.argv[2]) * w, float(sys.argv[3]) * h; fire = Image.open(R + '/app/src/main/assets/art/fire.webp').convert('RGBA'); cols = int(sys.argv[4]); rows = int(sys.argv[5]); fw, fh = fire.width // cols, fire.height // rows; fr = fire.crop((0, 0, fw, fh)); H = int(float(sys.argv[6]) * h); fr = fr.resize((fw * H // fh, H), Image.LANCZOS)
g = Image.new('RGB', p.size, (0, 0, 0)); ImageDraw.Draw(g).ellipse((fx - H * .9, fy - H * 1.35, fx + H * .9, fy + H * .45), fill=(150, 78, 22)); g = g.filter(ImageFilter.GaussianBlur(H * .45)); p = Image.fromarray(np.clip(np.asarray(p).astype(int) + np.asarray(g), 0, 255).astype(np.uint8)); p.paste(fr, (int(fx - fr.width / 2), int(fy - H * .92)), fr)
d = ImageDraw.Draw(p); F = R + '/app/src/main/res/font/'; a = ImageFont.truetype(F + 'alegreya_extrabold.ttf', 102); b = ImageFont.truetype(F + 'alegreya_sans_medium.ttf', 37)
d.text((92, 246), 'EchoReaderTAT', font=a, fill=(246, 234, 214)); d.text((98, 388), 'Английский по книгам: перевод под пальцем,', font=b, fill=(214, 200, 180)); d.text((98, 438), 'живые голоса без интернета', font=b, fill=(214, 200, 180)); p.convert('RGB').save(R + '/docs/img/banner.jpg', quality=89); p.convert('RGB').resize((960, 345)).save('/tmp/ban.png'); print(p.size, os.path.getsize(R + '/docs/img/banner.jpg') // 1024, 'КБ')
