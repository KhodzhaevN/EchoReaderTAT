import sys; sys.path.insert(0, __import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from kit import *
W = 2.55; HS = 3.35; H = 3.0           # the nave: half width, springing, rise
def build(seed=3, lod=1):
    s = reset()
    st = stone('wall', '#8b8174', '#5c544b', 1.0, True, (0.92, 0.40)); rb = stone('ribs', '#9a8f80', '#6a6156', 1.4, False, deep=0.35); fl = stone('floor', '#6d645a', '#453f39', 0.8, True, (0.9, 0.9), rough=0.38, deep=0.3)
    wd = wood('oak', '#22130b', '#5e3a1f'); wd2 = wood('oak2', '#1d110a', '#4b2d18', axis='Y'); ir = iron(); gd = gold()
    # the shell
    Y0, Y1 = -8.5, 1.75
    box('floor', (0, (Y0 + Y1) / 2, -0.05), (2 * W + 1, Y1 - Y0, 0.1), None).data.materials.append(fl)
    fm = bpy.data.objects['floor']; fm.data.materials.clear()
    # (the floor's slabs lie in XY: the brick pattern is laid by x and z, so the floor is its own wall laid down)
    fl2 = box('floor2', (0, (Y0 + Y1) / 2, 0), (2 * W + 1, Y1 - Y0, 0.1), None, rot=(0, 0, 0)); bpy.data.objects.remove(fl2)
    bpy.data.objects.remove(fm)
    f = box('floor', (0, (Y0 + Y1) / 2, -0.05), (2 * W + 1, 0.1, Y1 - Y0), fl); f.rotation_euler = (math.pi / 2, 0, 0)
    for sd in (-1, 1): w = box('side', (sd * (W + 0.2), (Y0 + Y1) / 2, HS / 2), (Y1 - Y0, 0.4, HS), st); w.rotation_euler = (0, 0, math.pi / 2)
    sweep_vault('vault', W, HS, H, Y0, Y1, stone('vault', '#7d7468', '#57504a', 1.0, False, deep=0.5))
    win = arch_points(1.42, 3.35, 2.1, 18)
    wall_with_arch('back', 2 * W + 1, HS + H + 0.6, win, 0.7, stone('back', '#8b8174', '#5c544b', 1.0, True, (0.92, 0.40), flat=True), Y1, 0.05, foot=1.2)
    # the window: a stone frame, a sill, leads
    fr = arch_points(1.45, 3.35, 2.13, 20); tube('frame', [(x, Y1 - 0.37, z) for x, z in [(-1.45, 1.2)] + fr + [(1.45, 1.2)]], 0.10, rb, res=4)
    fr2 = arch_points(1.66, 3.35, 2.36, 20); tube('frame2', [(x, Y1 - 0.36, z) for x, z in [(-1.66, 1.05)] + fr2 + [(1.66, 1.05)]], 0.06, rb, res=4)
    box('sill', (0, Y1 - 0.46, 1.14), (3.5, 0.56, 0.13), rb, 0.03)
    lead = iron('lead', '#171615', 0.5)
    import bisect
    def edge(x):
        for (a, z), (b, zz) in zip(win, win[1:]):
            if min(a, b) <= x <= max(a, b): return z + (zz - z) * (x - a) / (b - a + 1e-9)
        return 3.35
    def half(z):
        if z <= 3.35: return 1.42
        for (a, z0), (b, z1) in zip(win, win[1:]):
            if z0 <= z <= z1: return abs(a + (b - a) * (z - z0) / (z1 - z0 + 1e-9))
        return 0
    # three lights under a rose: stone bars, thin leads
    for x in (-0.48, 0.48): tube('bar', [(x, Y1 - 0.05, 1.15), (x, Y1 - 0.05, edge(x))], 0.042, rb, res=3)
    for cx in (-0.95, 0.0, 0.95):
        q = arch_points(0.47, 3.15, 0.68, 10, cx); tube('lancet', [(x, Y1 - 0.05, z) for x, z in q if z < edge(x) + 0.02], 0.034, rb, res=3)
    tube('rose', [(0.44 * math.cos(t * math.pi / 16), Y1 - 0.05, 4.40 + 0.44 * math.sin(t * math.pi / 16)) for t in range(32)], 0.036, rb, cyclic=True, res=3)
    for k in range(6): a = k * math.pi / 3 + math.pi / 6; tube('petal', [(0.17 * math.cos(a) + 0.13 * math.cos(t * math.pi / 8), Y1 - 0.03, 4.40 + 0.17 * math.sin(a) + 0.13 * math.sin(t * math.pi / 8)) for t in range(16)], 0.011, lead, cyclic=True)
    for z in [1.15 + 0.42 * i for i in range(1, 6)]: tube('ld', [(-1.42, Y1, z), (1.42, Y1, z)], 0.011, lead)
    for x in (-0.95, 0.0, 0.95): tube('ld', [(x, Y1, 1.15), (x, Y1, 3.8)], 0.009, lead)
    # bays: piers with half shafts, ribs of the vault, bookcases between
    piers = [-6.5, -3.8, -1.1, 1.6]
    for y in piers:
        for sd in (-1, 1):
            box('pier', (sd * (W - 0.10), y, HS / 2), (0.34, 0.42, HS), rb, 0.03)
            lathe('shaft', [(0.15, 0), (0.15, 0.1), (0.12, 0.16), (0.105, 0.24), (0.105, HS - 0.34), (0.12, HS - 0.28), (0.12, HS - 0.22), (0.19, HS - 0.05), (0.2, HS), (0, HS)], rb, 24, (sd * (W - 0.30), y, 0))
        rib('rib', W - 0.16, HS, H - 0.16, y, 0.10, rb, 22, HS)
    for i in range(len(piers) - 1):
        mid = (piers[i] + piers[i + 1]) / 2
        for sgn in (1, -1):
            # the cross ribs of each bay
            pts = []; a = arch_points(W - 0.06, HS, H - 0.1, 14); y0, y1 = (piers[i], piers[i + 1]) if sgn == 1 else (piers[i + 1], piers[i]); n = len(a)
            tube('xr', [(x, y0 + (y1 - y0) * k / (n - 1), z) for k, (x, z) in enumerate(a)], 0.055, rb, res=3)
        lathe('boss', [(0, 0), (0.14, 0.02), (0.16, 0.08), (0.1, 0.14), (0, 0.16)], gd, 20, (0, mid, HS + H - 0.3))
    bk = Books(seed)
    for i in range(len(piers) - 1):
        for sd in (-1, 1): shelf(bk, sd * (W - 0.02), piers[i] + 0.25, piers[i + 1] - 0.25, 0.14, 3.02, 0.34, -sd, wd, 7, back=wd2)
    # a ladder on its rail
    lx, ly = -W + 0.46, -2.0
    for dy in (-0.2, 0.2): tube('lad', [(lx + 0.42, ly + dy, 0.0), (lx + 0.02, ly + dy, 3.1)], 0.022, wd, res=3)
    for k in range(10): t = (k + 0.7) / 10.5; tube('rung', [(lx + 0.42 - 0.40 * t, ly - 0.2, 3.1 * t), (lx + 0.42 - 0.40 * t, ly + 0.2, 3.1 * t)], 0.015, wd)
    # the carpet to the lectern
    cp = M('carpet'); o = cp.obj(); n = cp.n('ShaderNodeTexNoise'); n.inputs['Scale'].default_value = 90; cp.l(o, n.inputs['Vector']); cp.l(ramp(cp, n.outputs[0], [(0.3, '#3e0f10'), (0.8, '#8a2420')]), cp.b.inputs['Base Color']); cp.set(rough=0.95, sheen=0.5); cp.l(bump(cp, n.outputs[0], 0.5, 0.01), cp.b.inputs['Normal'])
    box('rug', (0, -2.6, 0.012), (1.5, 9.5, 0.018), cp.m, 0.006)
    for sd in (-1, 1): box('rugb', (sd * 0.66, -2.6, 0.0225), (0.05, 9.5, 0.004), plain('rugb', '#b98a3e', 0.8))
    # the lectern with the book one is at
    L = (-0.04, -4.72)
    lathe('lecfoot', [(0.0, 0.0), (0.34, 0.0), (0.34, 0.05), (0.27, 0.09), (0.20, 0.13), (0.10, 0.2), (0.075, 0.32), (0.10, 0.44), (0.075, 0.56), (0.06, 0.86), (0.10, 0.98), (0.12, 1.02), (0, 1.02)], wd, 36, (L[0], L[1], 0))
    tilt = math.radians(33); box('desk', (L[0], L[1], 1.12), (0.94, 0.66, 0.045), wood('desk', '#2a180d', '#75491f', axis='X'), 0.012, rot=(tilt, 0, 0))
    box('lip', (L[0], L[1] - 0.315, 1.12 - 0.155), (0.94, 0.05, 0.08), wd, 0.012, rot=(tilt, 0, 0))
    b = open_book('book', (L[0], L[1] - 0.012, 1.155), (0.345, 0.50), (tilt, 0, 0), page_mat(rows=17), plain('bcov', '#5a1d18', 0.5))
    tube('ribbon', [(0.02, L[1] + 0.20, 1.34), (0.03, L[1] - 0.02, 1.215), (0.05, L[1] - 0.27, 1.045), (0.06, L[1] - 0.345, 0.93), (0.05, L[1] - 0.35, 0.80)], 0.008, plain('rib', '#a3261f', 0.6), taper=[1, 1, 1, 1, .8])
    # a pile of books by the lectern and one more on the other side
    r = random.Random(11)
    def pile(x, y, n, z=0.0):
        for _ in range(n):
            t = r.uniform(0.05, 0.085); box('pl', (x + r.uniform(-.02, .02), y + r.uniform(-.02, .02), z + t / 2), (r.uniform(.24, .32), r.uniform(.32, .40), t), r.choice(bk.mats), 0.01, rot=(0, 0, r.uniform(-.5, .5))); z += t
        return z
    pile(-1.22, -3.25, 7); pile(-1.48, -2.7, 4); pile(1.05, -3.3, 6); pile(1.38, -2.7, 3)
    # the cat looks at the window
    def cat(x, y, z, k=1.0, turn=0.0):
        """Sits with its back to us and looks up at the window, its tail round its feet: one smooth body grown out of simple solids."""
        import numpy as np
        from skimage.measure import marching_cubes
        st = .0058; lo = np.array([-.34, -.30, -.02]); hi = np.array([.34, .30, .60]); g = [np.arange(lo[i], hi[i], st) for i in range(3)]; P = np.stack(np.meshgrid(*g, indexing='ij'), -1).astype(np.float32)
        def ell(c, r, p=P): q = (p - np.array(c, np.float32)) / np.array(r, np.float32); l = np.linalg.norm(q, axis=-1); return (l - 1) * min(r)
        def cap(a, b, ra, rb, p=P): a, b = np.array(a, np.float32), np.array(b, np.float32); d = b - a; t = np.clip(((p - a) @ d) / (d @ d), 0, 1); return np.linalg.norm(p - a - t[..., None] * d, axis=-1) - (ra + (rb - ra) * t)
        def mix(u, v, kk): h = np.clip(.5 + .5 * (v - u) / kk, 0, 1); return v + (u - v) * h - kk * h * (1 - h)
        f = ell((0, 0, .085), (.128, .145, .100)); f = mix(f, cap((0, .005, .13), (0, .060, .30), .098, .064), .05); f = mix(f, ell((0, .075, .24), (.070, .070, .105)), .05)
        for sd in (-1, 1): f = mix(f, ell((sd * .083, .035, .062), (.058, .100, .066)), .030); f = mix(f, cap((sd * .042, .125, .16), (sd * .040, .150, .018), .030, .024), .025); f = mix(f, ell((sd * .040, .172, .016), (.026, .040, .018)), .012)
        f = mix(f, cap((0, .060, .29), (0, .070, .37), .058, .052), .045)
        # the head is turned to the right and up
        yaw, up = -.72, .20; Q = P - np.array([0, .072, .405], np.float32); cy, sy = math.cos(-yaw), math.sin(-yaw); X = Q[..., 0] * cy - Q[..., 1] * sy; Y = Q[..., 0] * sy + Q[..., 1] * cy; Z = Q[..., 2]; cu, su = math.cos(-up), math.sin(-up); H = np.stack([X, Y * cu - Z * su, Y * su + Z * cu], -1)
        hd = ell((0, 0, .008), (.072, .068, .062), H); hd = mix(hd, ell((0, .022, -.012), (.070, .050, .042), H), .03); hd = mix(hd, ell((0, .068, -.018), (.030, .026, .021), H), .022); hd = mix(hd, ell((0, .058, .006), (.016, .030, .014), H), .02)
        for sd in (-1, 1): E = H.copy(); E[..., 1] = (E[..., 1] + .004) * 1.55; hd = mix(hd, cap((sd * .044, 0, .048), (sd * .058, 0, .122), .031, .003, E) * .62, .012)
        f = mix(f, hd, .035); pts = [(-.02, -.125, .028), (.05, -.178, .024), (.13, -.195, .022), (.205, -.165, .022), (.25, -.10, .024), (.255, -.035, .028), (.235, .02, .034)]
        for i in range(len(pts) - 1): f = mix(f, cap(pts[i], pts[i + 1], .025 - .0012 * i, .0238 - .0012 * i), .014)
        v, fc, _, _ = marching_cubes(f.astype(np.float32), 0.0, spacing=(st, st, st)); v = v + lo; v[:, 2] = np.maximum(v[:, 2], 0.0); me = bpy.data.meshes.new('cat'); me.from_pydata(v.tolist(), [], fc[:, ::-1].tolist()); me.update(); o = bpy.data.objects.new('cat', me); link(o); o.location = (x, y, z); o.scale = (k, k, k); o.rotation_euler = (0, 0, turn)
        for q in me.polygons: q.use_smooth = True
        sm = o.modifiers.new('sm', 'SMOOTH'); sm.factor = .5; sm.iterations = 6
        fur = M('fur'); ob = fur.obj(); n = fur.n('ShaderNodeTexNoise'); n.inputs['Scale'].default_value = 120; n.inputs['Detail'].default_value = 4; mp = fur.n('ShaderNodeMapping'); mp.inputs['Scale'].default_value = (1, 1, .22); fur.l(ob, mp.inputs['Vector']); fur.l(mp.outputs[0], n.inputs['Vector']); fur.set(base=hexc('#1b1613'), rough=.62, spec=.3, sheen=.22); fur.l(bump(fur, n.outputs[0], .55, .006), fur.b.inputs['Normal']); me.materials.append(fur.m)
    cat(-0.70, -3.95, 0.0, 1.12, -0.30)
    # the torch on its iron arm, near the eye on the right
    T = Vector((1.06, -5.62, 2.36))
    box('plate', (W - 0.40, T.y, 2.06), (0.05, 0.16, 0.42), ir, 0.015)
    tube('arm', [(W - 0.40, T.y, 2.02), (W - 0.62, T.y, 1.93), (W - 0.9, T.y, 1.93), (T.x + 0.12, T.y, 2.03), (T.x, T.y, 2.12)], 0.026, ir, res=4)
    lathe('hold', [(0.0, 0), (0.035, 0), (0.05, 0.03), (0.06, 0.10), (0.085, 0.17), (0.09, 0.20), (0.07, 0.20), (0.05, 0.1), (0, 0.08)], ir, 28, (T.x, T.y, T.z - 0.36))
    lathe('stick', [(0.0, 0), (0.030, 0.0), (0.036, 0.2), (0.046, 0.5), (0.05, 0.6), (0, 0.6)], wood('stick', '#2a1a0e', '#6a4526'), 20, (T.x, T.y, T.z - 0.78))
    lathe('cloth', [(0, 0), (0.052, 0.0), (0.072, 0.05), (0.078, 0.11), (0.066, 0.18), (0.03, 0.22), (0, 0.225)], plain('cloth', '#1a1310', 0.95), 20, (T.x, T.y, T.z - 0.20))
    for zz in (0.055, 0.15): tube('band', [(T.x + 0.088 * math.cos(a * math.pi / 12), T.y + 0.088 * math.sin(a * math.pi / 12), T.z - 0.20 + zz) for a in range(24)], 0.007, ir, cyclic=True)
    # lanterns deep in the hall
    lamps = [(-1.28, -2.5, 3.5), (1.30, -0.4, 3.5)]
    gl = glow('lampglow', '#ffb65a', 28.0)
    for x, y, z in lamps:
        tube('chain', [(x, y, z + 0.22), (x, y, 5.6)], 0.008, ir)
        lathe('lamp', [(0.0, 0.24), (0.03, 0.22), (0.14, 0.13), (0.15, 0.11), (0.15, 0.10)], ir, 6, (x, y, z)); lathe('lampb', [(0.15, -0.15), (0.15, -0.17), (0.09, -0.21), (0, -0.23)], ir, 6, (x, y, z))
        for k in range(6): a = k * math.pi / 3; tube('lb', [(x + .145 * math.cos(a), y + .145 * math.sin(a), z - .15), (x + .145 * math.cos(a), y + .145 * math.sin(a), z + .11)], 0.007, ir)
        fl_ = lathe('lflame', [(0, -0.07), (0.022, -0.05), (0.03, -0.02), (0.02, 0.03), (0, 0.075)], gl, 12, (x, y, z - 0.02)); fl_['group'] = 'torch'; 
        light('POINT', (x, y, z), (1.0, 0.55, 0.22), 26, 0.05, group='torch')
    # light: the moon in the window, the sky, the day; the torch in two places, for its shadows to sway
    light('SUN', (0, 12, 8), (0.55, 0.70, 1.0), 9.0, rot=(math.radians(-57), 0, math.radians(-10)), group='moon', angle=0.012)
    a = light('AREA', (0, Y1 + 2.6, 3.9), (0.36, 0.52, 1.0), 900, 5.0, group='moon', size_y=6.0); a.rotation_euler = (math.radians(-90), 0, 0)
    light('SUN', (0, 12, 8), (1.0, 0.86, 0.66), 46, rot=(math.radians(-55), 0, math.radians(-10)), group='day', angle=0.02)
    a = light('AREA', (0, Y1 + 2.6, 3.9), (0.86, 0.93, 1.0), 4200, 5.0, group='day', size_y=6.0); a.rotation_euler = (math.radians(-90), 0, 0)
    # by day the hall is lit from behind the eye too: tall windows one does not see
    a = light('AREA', (0, -8.3, 3.6), (1.0, 0.93, 0.82), 520, 3.6, group='day', size_y=3.2); a.rotation_euler = (math.radians(78), 0, 0)
    light('POINT', T + Vector((0.0, -0.02, 0.10)), (1.0, 0.50, 0.17), 210, 0.07, group='torch')
    light('POINT', T + Vector((-0.10, 0.07, 0.22)), (1.0, 0.50, 0.17), 210, 0.05, group='torchB')
    for x, y, z in lamps: light('POINT', (x + 0.02, y, z + 0.03), (1.0, 0.55, 0.22), 26, 0.05, group='torchB')
    camera((0.0, -7.9, 2.02), (0.0, 1.0, 2.14), 26.5, 1080, 1340)
    print('факел', spot(T + Vector((0, 0, 0.02))), 'верх', spot(T + Vector((0, 0, 0.5))), 'книга', spot((0, L[1], 1.16)), 'углы книги', spot((L[0]-0.35, L[1] - 0.21, 1.03)), spot((L[0]+0.35, L[1] + 0.21, 1.31)), 'подоконник', spot((-1.3, Y1 - 0.4, 1.36)), spot((1.3, Y1 - 0.4, 1.36)), 'лампы', [spot(p) for p in lamps])
    print('предметов', len(bpy.data.objects))
    return s
AMB = dict(moon=((0.10, 0.17, 0.36), 0.16), day=((1.0, 0.94, 0.85), 0.9))
if __name__ == '__main__':
    sc = float(sys.argv[1]); sm = int(sys.argv[2]); what = sys.argv[3].split(','); build()
    if len(sys.argv) > 4 and sys.argv[4] == 'near':
        c = bpy.context.scene.camera; c.location = (-0.05, -6.6, 0.60); c.data.lens = 62; aim(c, (-0.58, -3.95, 0.40)); bpy.context.scene.render.resolution_y = 760
        # (the lectern stands in the way here)
        for o in bpy.data.objects:
            b = [o.matrix_world @ Vector(v) for v in o.bound_box]; xs = [v.x for v in b]; ys = [v.y for v in b]; zs = [v.z for v in b]
            if o.type in ('MESH', 'CURVE') and max(xs) - min(xs) < 1.4 and max(ys) - min(ys) < 1.4 and abs((max(xs) + min(xs)) / 2) < .75 and -5.9 < (max(ys) + min(ys)) / 2 < -4.3 and max(zs) > .02: o.hide_render = True; o['group'] = ''
    if len(sys.argv) > 4 and sys.argv[4] == 'wide':
        # (the picture on top of the README)
        c = bpy.context.scene.camera; c.location = (0.0, -7.6, 1.95); c.data.lens = 27; aim(c, (0.0, 1.0, 1.92)); bpy.context.scene.render.resolution_x = 1920; bpy.context.scene.render.resolution_y = 690
        print('факел', spot(T + Vector((0, 0, 0.02))), spot(T + Vector((0, 0, 0.5)))) if 'T' in globals() else None
    for w in what: render((sys.argv[5] if len(sys.argv) > 5 else 'out/hall') + '_%s.exr' % w, [w] if w != 'torchB' else ['torchB'], sm, sc, AMB.get(w))
