"""«Страница книги»: a niche in the library's wall where the book chosen stands between candles; the same place shows a find."""
import sys; sys.path.insert(0, __import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from kit import *
W, S, H = .66, .76, .66
def build(seed=4):
    reset(); r = random.Random(seed); wl = stone('wall', '#85796b', '#564d44', 1.15, True, (.44, .21), flat=True); rb = stone('ribs', '#a89b8c', '#776c60', 1.8, False, deep=.35); sh = stone('shell', '#8d8173', '#5d544a', 1.5, False, deep=.45); brass = gold('brass', '#d3a24a', .24); ir = iron()
    a = arch_points(W, S, H, 30); o = wall_with_arch('w', 5, 3.2, a, .30, wl, .15, .03, foot=-.3, z0=-1.4)
    # the hollow: as deep as it is wide, and closing above as a shell
    def half(z):
        if z <= S: return W
        p = [(x, q) for x, q in a if x <= 1e-6]
        for (x0, z0), (x1, z1) in zip(p, p[1:]):
            if z0 <= z <= z1: return -(x0 + (x1 - x0) * (z - z0) / (z1 - z0 + 1e-9))
        return 0.0
    N = 48; zs = [S * i / 10 for i in range(11)] + [S + (H - .002) * math.sin(math.pi / 2 * i / 26) for i in range(1, 27)]; vs = []; fs = []
    for z in zs:
        w = half(z)
        for j in range(N + 1): t = math.pi * j / N; rip = 1.0 - (.030 * abs(math.sin(t * 7)) * min(1, max(0, (z - S + .10) / .2)) if z > S - .1 else 0); vs.append((w * math.cos(t) * rip, .02 + .62 * w * math.sin(t) * rip, z))
    for i in range(len(zs) - 1):
        for j in range(N): k = N + 1; fs.append((i * k + j, i * k + j + 1, (i + 1) * k + j + 1, (i + 1) * k + j))
    me = bpy.data.meshes.new('shell'); me.from_pydata(vs, [], fs); me.update(); o = bpy.data.objects.new('shell', me); link(o); me.materials.append(sh)
    for p in me.polygons: p.use_smooth = True
    tube('band', [(W * .992 * math.cos(math.pi * j / 40), .02 + .615 * W * math.sin(math.pi * j / 40), S - .03) for j in range(41)], .020, rb, res=4)
    # mouldings round it, the stone in the crown
    for off, rr, y in ((.045, .042, -.03), (.115, .024, -.02)): q = arch_points(W + off, S, H + off * 1.1, 40); tube('m', [(-W - off, y, -.02)] + [(x, y, z) for x, z in q] + [(W + off, y, -.02)], rr, rb, res=5)
    box('key', (0, -.05, S + H + .09), (.15, .16, .26), rb, .03)
    for sd in (-1, 1): box('cap', (sd * (W + .07), -.05, S - .01), (.21, .14, .07), rb, .015); box('cap2', (sd * (W + .07), -.045, S + .04), (.17, .12, .03), rb, .01)
    # the shelf it all stands on
    box('ledge', (0, .08, -.045), (2.6, .80, .09), rb, .022); box('under', (0, .12, -.13), (2.5, .66, .09), rb, .03); box('under2', (0, .14, -.30), (2.4, .60, .26), wl, .01)
    wax = M('wax').set(base=hexc('#efe2c4'), rough=.5, sss=.35).m; cand = []
    def candle(x, y, h, tall, R=.026):
        lathe('st', [(0, 0), (.075, 0), (.078, .012), (.055, .022), (.018, .040), (.014, .05 + tall * .4), (.024, .055 + tall * .45), (.014, .06 + tall * .5), (.013, .04 + tall), (.040, .055 + tall), (.044, .068 + tall), (.030, .066 + tall), (0, .066 + tall)], brass, 44, (x, y, 0)); z = .06 + tall
        lathe('cn', [(0, z), (R, z), (R * 1.02, z + h * .5), (R * .96, z + h - .008), (R * .80, z + h), (R * .5, z + h - .010), (0, z + h - .014)], wax, 30, (x, y, 0)); tube('wick', [(x, y, z + h - .012), (x + .002, y, z + h + .016)], .0035, ir)
        for i in range(4): t = r.uniform(0, 6.28); l = r.uniform(.03, .09); lathe('drip', [(0, -l), (.0045, -l + .004), (.0035, -l * .5), (.0055, 0), (0, .002)], wax, 10, (x + R * math.cos(t), y + R * math.sin(t), z + h - .006))
        cand.append((x, y, z + h + .012))
    candle(-.525, -.10, .20, .20); candle(.50, -.06, .25, .10); candle(.605, -.19, .11, .05, .030)
    # a bunch of keys on the left, a feather in its ink on the right would stand before the book: only small things at the very edges
    kx, ky = -.62, -.235; tube('kr', [(kx + .038 * math.cos(t * math.pi / 15), ky + .030 * math.sin(t * math.pi / 15), .008 + .004 * math.sin(t)) for t in range(30)], .0045, ir, cyclic=True)
    for an, l in ((-.15, .13), (.35, .11), (-.7, .12)): ux, uy = math.cos(an), math.sin(an); x0, y0 = kx + .035 * ux, ky + .028 * uy; tube('kk', [(x0, y0, .010), (x0 + l * ux, y0 + l * uy, .008)], .0055, brass); tube('kb', [(x0 + l * ux * .95, y0 + l * uy * .95, .008), (x0 + l * ux * .95 - .024 * uy, y0 + l * uy * .95 + .024 * ux, .008)], .005, brass); tube('kh', [(x0 + .016 * math.cos(t) - .012 * ux, y0 + .016 * math.sin(t) - .012 * uy, .010) for t in [k * .42 for k in range(15)]], .005, brass, cyclic=True)
    # ivy from above, down the left side and a little on the right
    lf = M('ivy'); oo = lf.obj(); n = lf.n('ShaderNodeObjectInfo'); lf.l(ramp(lf, n.outputs['Random'], [(.0, '#1c3a1e'), (.5, '#2f5a2a'), (1., '#5a7d38')]), lf.b.inputs['Base Color']); lf.set(rough=.42, sss=.08); stem = plain('stem', '#3a2a18', .8)
    shape = [(0, 0), (.30, -.16), (.52, .02), (.40, .26), (.58, .50), (.28, .56), (0, 1.0), (-.28, .56), (-.58, .50), (-.40, .26), (-.52, .02), (-.30, -.16)]
    def leaf(p, s, rot):
        me = bpy.data.meshes.new('lf'); vs = [(0, .34, -.10)] + [(x, y, .10 * abs(x) - .05 * y) for x, y in shape]; me.from_pydata(vs, [], [(0, i + 1, (i + 1) % len(shape) + 1) for i in range(len(shape))]); me.update(); o = bpy.data.objects.new('lf', me); link(o); o.location = p; o.scale = (s, s, s); o.rotation_euler = rot; me.materials.append(lf.m)
        for q in me.polygons: q.use_smooth = True
    def vine(pts, k, size):
        tube('vn', pts, .006, stem, taper=[1.3 - .9 * i / (len(pts) - 1) for i in range(len(pts))])
        for i in range(k):
            f = (i + r.random()) / k * (len(pts) - 1); j = min(int(f), len(pts) - 2); q = Vector(pts[j]).lerp(Vector(pts[j + 1]), f - j); s = size * r.uniform(.6, 1.15) * (1 - .35 * i / k); leaf((q.x + r.uniform(-.045, .045), q.y - r.uniform(.01, .05), q.z + r.uniform(-.03, .03)), s, (math.radians(r.uniform(60, 115)), r.uniform(-.5, .5), r.uniform(2.3, 4.0)))
    vine([(-.16, -.10, 1.66), (-.34, -.115, 1.56), (-.52, -.12, 1.40), (-.68, -.12, 1.20), (-.76, -.12, .98), (-.80, -.12, .78), (-.79, -.13, .60)], 62, .070); vine([(-.52, -.13, 1.42), (-.60, -.15, 1.26), (-.57, -.16, 1.10), (-.60, -.16, .97)], 20, .055); vine([(-.10, -.10, 1.66), (.14, -.13, 1.60), (.34, -.13, 1.52), (.52, -.13, 1.44), (.62, -.14, 1.30)], 30, .060)
    # light
    a = light('AREA', (-2.2, -3.0, 3.0), (.34, .50, 1.0), 120, 1.0, group='moon'); aim(a, (0, .1, .6)); a = light('AREA', (1.8, -2.6, 1.0), (.30, .42, .9), 14, 1.6, group='moon'); aim(a, (0, .1, .6))
    a = light('AREA', (-2.0, -3.0, 3.0), (1.0, .92, .78), 340, 1.1, group='day'); aim(a, (0, .1, .6)); a = light('AREA', (2.0, -2.8, 1.2), (.86, .93, 1.0), 120, 2.0, group='day'); aim(a, (0, .1, .6))
    for g, dx in (('torch', -.012), ('torchB', .014)):
        for i, c in enumerate(cand): light('POINT', (c[0] + dx, c[1] - .01, c[2] + .035), (1.0, .56, .22), [12, 12, 8.5][i], .014, group=g)
        a = light('AREA', (dx * 10, -1.8, 1.0), (1.0, .55, .24), 7, 1.0, group=g); aim(a, (0, .2, .5))
    camera((0, -5.0, .90), (0, 0, .655), 96, 1080, 1120)
    print('свечи', [spot(c) for c in cand], 'пол', spot((0, -.05, 0)), 'ниша', spot((-W, 0, S)), spot((W, 0, S)), 'верх', spot((0, 0, S + H)), 'книга', spot((-.33, -.05, 0)), spot((.33, -.05, .97)))
AMB = dict(moon=((0.10, 0.17, 0.36), 0.42), day=((1.0, 0.94, 0.85), 0.55))
if __name__ == '__main__':
    build(); sc = float(sys.argv[1]); sm = int(sys.argv[2]); out = sys.argv[4]
    for w in sys.argv[3].split(','): render('%s_%s.exr' % (out, w), [w], sm, sc, AMB.get(w))
