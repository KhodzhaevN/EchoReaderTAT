"""The door of a room: a wall with an arch, one leaf of a heavy double door, a chest that opens."""
import sys; sys.path.insert(0, __import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from kit import *
DW, DS, DH = 1.0, 2.0, 1.25             # half the doorway, where the arch springs, its rise
def leaf(mat_side=1):
    """The left leaf: planks under straps of iron, a ring; its hinge is at x = -DW."""
    wd = wood('plank', '#1f1009', '#6a3d1e', axis='Z', rough=.86, coat=0.0, ring=6); ir = iron('strap', '#2b2826', .38); gd = gold('ring', '#c99a45', .26); a = arch_points(DW, DS, DH, 26); pts = [p for p in a if p[0] <= 1e-6]; n = 5
    def topz(x):
        for (x0, z0), (x1, z1) in zip(pts, pts[1:]):
            if x0 <= x <= x1: return z0 + (z1 - z0) * (x - x0) / (x1 - x0 + 1e-9)
        return DS
    r = random.Random(3)
    for i in range(n):
        x0 = -DW + DW * i / n + .004; x1 = -DW + DW * (i + 1) / n - .004; k = 8; me = bpy.data.meshes.new('pl'); vs = []; fs = []; d = r.uniform(-.004, .004)
        for j in range(k + 1):
            x = x0 + (x1 - x0) * j / k; e = min(j, k - j) / k; y = -.035 + d + (.008 if j in (0, k) else 0); vs += [(x, y, .01), (x, y, topz(max(-DW, min(-1e-4, x))) - .012)]
        for j in range(k): fs.append((j * 2, j * 2 + 2, j * 2 + 3, j * 2 + 1))
        me.from_pydata(vs, [], fs); me.update(); o = bpy.data.objects.new('pl', me); link(o); me.materials.append(wd); so = o.modifiers.new('s', 'SOLIDIFY'); so.thickness = .06; so.offset = -1
        for p in me.polygons: p.use_smooth = False
    # a frame of wood round the leaf
    edge = [(-DW + .03, -.045, .03)] + [(x + .03 if x < -.5 else x + .012, -.045, z - .028) for x, z in pts if x < -.02] + [(-.03, -.045, topz(-.03) - .04), (-.03, -.045, .03)]; tube('fr', edge, .030, wd, cyclic=True, res=3)
    # straps: from the hinge, with a fork at the end
    for z in (.42, 1.22, 2.02):
        tube('st', [(-DW + .0, -.062, z), (-.30, -.062, z)], .026, ir, res=2); lathe('hin', [(0, -.07), (.034, -.07), (.034, .07), (0, .07)], ir, 20, (-DW + .01, -.062, z))
        for sg in (-1, 1): tube('fk', [(-.34, -.062, z), (-.24, -.062, z + sg * .05), (-.17, -.060, z + sg * .12), (-.20, -.058, z + sg * .17), (-.25, -.056, z + sg * .15)], .016, ir, res=2, taper=[1.2, 1.1, 1, .8, .5])
        lathe('tip', [(0, 0), (.028, 0), (.018, .014), (0, .02)], ir, 16, (-.30, -.082, z), (math.pi / 2, 0, 0))
        for x in (-.90, -.74, -.58, -.42): lathe('nail', [(0, 0), (.021, 0), (.016, .012), (0, .018)], ir, 14, (x, -.086, z), (math.pi / 2, 0, 0))
    for x in [-DW + DW * (i + .5) / n for i in range(n)]:
        for z in (.16, .74, 1.56, 1.86, 2.36, 2.62):
            if z < topz(x) - .10: lathe('nail', [(0, 0), (.015, 0), (.011, .009), (0, .013)], ir, 12, (x, -.036, z), (math.pi / 2, 0, 0))
    # the ring one pulls by
    lathe('pl', [(0, 0), (.075, 0), (.070, .010), (.045, .018), (.020, .030), (0, .032)], ir, 28, (-.155, -.045, 1.08), (math.pi / 2, 0, 0)); tube('ring', [(-.155 + .085 * math.cos(t * math.pi / 18), -.092, 1.00 + .085 * math.sin(t * math.pi / 18)) for t in range(36)], .013, gd, cyclic=True, res=4)
def lights_front():
    for sd in (-1, 1): light('POINT', (sd * 1.75, -1.35, 2.25), (1.0, .52, .20), 62, .10, group='l')
    a = light('AREA', (0, -4.2, 3.6), (.50, .62, 1.0), 60, 2.5, group='l'); aim(a, (0, 0, 1.5)); light('POINT', (0, -2.2, .6), (1.0, .60, .30), 16, .5, group='l')
def cam(w, h, width, zc): c = camera((0, -9, zc), (0, 0, zc), 50, w, h); c.data.type = 'ORTHO'; c.data.ortho_scale = width; return c
def build_leaf(): reset(); leaf(); lights_front(); c = cam(480, 1560, 1.0, 1.625); c.location.x = -.5; c.data.sensor_fit = 'HORIZONTAL'
def build_wall():
    reset(); st = stone('wall', '#857b6e', '#564e46', 1.1, True, (.66, .30), flat=True); rb = stone('ribs', '#a3978a', '#70665b', 1.5, False, deep=.4); a = arch_points(DW, DS, DH, 24); ir = iron(); wall_with_arch('w', 7, 7.2, a, .5, st, .18, .02, foot=-.5, z0=-3.2)
    # voussoirs round the arch
    b = arch_points(DW + .17, DS, DH + .20, 24); pts = [(-DW - .17, .0)] + b + [(DW + .17, 0)]
    def along(t, off):
        q = arch_points(DW + off, DS, DH + off * 1.15, 60); q = [(-DW - off, -.4)] + q + [(DW + off, -.4)]; L = [0]
        for (x0, z0), (x1, z1) in zip(q, q[1:]): L.append(L[-1] + math.hypot(x1 - x0, z1 - z0))
        d = t * L[-1]
        for i in range(len(q) - 1):
            if L[i] <= d <= L[i + 1]: k = (d - L[i]) / (L[i + 1] - L[i] + 1e-9); return (q[i][0] + (q[i + 1][0] - q[i][0]) * k, q[i][1] + (q[i + 1][1] - q[i][1]) * k)
        return q[-1]
    N = 23
    for i in range(N):
        t0 = (i + .04) / N; t1 = (i + .96) / N; me = bpy.data.meshes.new('vs'); vs = []; fs = []; S = 6
        for j in range(S + 1):
            t = t0 + (t1 - t0) * j / S
            for off in (.0, .34 if i != N // 2 else .44): x, z = along(t, off); vs += [(x, -.14 if i != N // 2 else -.20, z), (x, .10, z)]
        for j in range(S): k = j * 4; fs += [(k, k + 4, k + 6, k + 2), (k + 2, k + 6, k + 7, k + 3), (k + 1, k + 5, k + 4, k)]
        fs += [(0, 2, 3, 1), (S * 4, S * 4 + 1, S * 4 + 3, S * 4 + 2)]; me.from_pydata(vs, [], fs); me.update(); o = bpy.data.objects.new('vs', me); link(o); me.materials.append(rb); bv = o.modifiers.new('b', 'BEVEL'); bv.width = .018; bv.segments = 3
        bmm = bmesh.new(); bmm.from_mesh(me); bmesh.ops.recalc_face_normals(bmm, faces=bmm.faces); bmm.to_mesh(me); bmm.free()
    # steps, a torch on either side
    for i in range(8): box('step', (0, -.40 - i * .30, -.09 - i * .17), (2.9 + i * .42, .62, .17), rb, .02)
    for sd in (-1, 1):
        x = sd * 1.53; box('pt', (x, -.10, 1.72), (.11, .05, .34), ir, .012); tube('ar', [(x, -.12, 1.66), (x, -.30, 1.62), (x, -.40, 1.72)], .020, ir); lathe('hd', [(0, 0), (.03, 0), (.05, .06), (.075, .13), (.060, .13), (0, .05)], ir, 24, (x, -.40, 1.70)); lathe('sk', [(0, -.42), (.022, -.42), (.036, .0), (.040, .12), (0, .12)], wood('stick', '#2a1a0e', '#6a4526'), 18, (x, -.40, 1.74)); lathe('cl', [(0, 0), (.046, 0), (.062, .05), (.055, .12), (0, .16)], plain('cloth', '#1a1310', .95), 18, (x, -.40, 1.80))
        light('POINT', (x, -.46, 2.02), (1.0, .50, .17), 34, .06, group='l')
    a = light('AREA', (0, -4.2, 3.9), (.50, .62, 1.0), 70, 2.5, group='l'); aim(a, (0, 0, 1.5)); light('POINT', (0, -2.4, .6), (1.0, .60, .30), 14, .5, group='l')
    cam(1080, 2340, 3.7, 1.35); print('факелы', spot((1.53, -.40, 1.93)), spot((1.53, -.40, 2.43)), 'проём', spot((-DW, 0, 0)), spot((DW, 0, DS + DH)), 'порог', spot((0, 0, 0)))
def build_chest(k):
    """[k] 0…1 — how far the lid is open."""
    reset(); wd = wood('cw', '#241309', '#7a4722', axis='X', rough=.5); ir = gold('cb', '#b98a3e', .34); dk = iron('ci', '#2b2826', .4); W, D, Hh = 1.0, .62, .42
    for (x, y, z, a, b, c) in [(0, -D / 2, Hh / 2, W, .04, Hh), (0, D / 2, Hh / 2, W, .04, Hh), (-W / 2, 0, Hh / 2, .04, D, Hh), (W / 2, 0, Hh / 2, .04, D, Hh), (0, 0, .02, W, D, .04)]: box('cs', (x, y, z), (a, b, c), wd, .010)
    for z in (.14, .28): box('gp', (0, -D / 2 - .0215, z), (W - .02, .004, .006), plain('gapm', '#0c0705', .9))
    for x in (-.36, .36): box('bn', (x, -D / 2 - .012, Hh / 2), (.085, .05, Hh + .01), ir, .010)
    for sx in (-1, 1): box('cr', (sx * (W / 2 - .005), -D / 2 + .005, Hh / 2), (.06, .06, Hh + .012), ir, .012)
    box('rm', (0, -D / 2 - .008, Hh - .02), (W + .02, .05, .04), ir, .008)
    hinge = bpy.data.objects.new('hinge', None); link(hinge); hinge.location = (0, D / 2, Hh); hinge.rotation_euler = (-math.radians(112) * k, 0, 0); parts = []; q = 16; R = D / 2
    def barrel(x0, x1, r0, r1, mat):
        me = bpy.data.meshes.new('lid'); vs = []; fs = []
        for i in range(q + 1):
            t = math.pi * i / q; cy, cz = -R + R * 0 , 0
            for x in (x0, x1):
                for rr in (r0, r1): vs.append((x, -R - rr * math.cos(t), rr * math.sin(t) * .72))
        for i in range(q): a = i * 4; fs += [(a, a + 2, a + 6, a + 4), (a + 1, a + 5, a + 7, a + 3), (a, a + 4, a + 5, a + 1), (a + 2, a + 3, a + 7, a + 6)]
        fs += [(0, 1, 3, 2), (q * 4, q * 4 + 2, q * 4 + 3, q * 4 + 1)]; me.from_pydata(vs, [], fs); me.update(); o = bpy.data.objects.new('lid', me); link(o); me.materials.append(mat); o.parent = hinge; bmm = bmesh.new(); bmm.from_mesh(me); bmesh.ops.recalc_face_normals(bmm, faces=bmm.faces); bmm.to_mesh(me); bmm.free(); bv = o.modifiers.new('b', 'BEVEL'); bv.width = .008; bv.segments = 2; bv.limit_method = 'ANGLE'
        for p in me.polygons: p.use_smooth = False
    barrel(-W / 2 - .01, W / 2 + .01, R - .035, R + .005, wd)
    for x in (-.36, .36): barrel(x - .043, x + .043, R, R + .028, ir)
    for sx in (-1, 1): x = sx * (W / 2 - .012); barrel(x - .03, x + .03, R - .01, R + .022, ir)
    for o, loc in ((box('lk', (0, 0, 0), (.16, .03, .15), ir, .016), (0, -D - .030, .0)),): o.parent = hinge; o.location = loc
    kh = lathe('kh', [(0, 0), (.016, 0), (.016, .006), (0, .006)], plain('khm', '#0a0605', .9), 20, (0, 0, 0), (math.pi / 2, 0, 0)); kh.parent = hinge; kh.location = (0, -D - .046, .012)
    # gold inside, and its light
    gd = gold('coin', '#e0ad45', .22); r = random.Random(5)
    for i in range(230): lathe('co', [(0, 0), (.030, 0), (.031, .003), (.030, .006), (0, .006)], gd, 14, (r.uniform(-.44, .44), r.uniform(-.24, .24), Hh - .13 + .07 * math.cos(r.uniform(-1.4, 1.4)) + r.uniform(0, .03)), (r.uniform(-.7, .7), r.uniform(-.7, .7), 0))
    light('POINT', (-1.5, -1.6, 1.6), (1.0, .56, .24), 70, .12, group='l'); light('POINT', (1.5, -1.5, 1.5), (1.0, .56, .24), 46, .12, group='l'); a = light('AREA', (0, -2.6, 2.6), (.55, .66, 1.0), 26, 1.6, group='l'); aim(a, (0, 0, .3))
    if k > .02: light('POINT', (0, -.02, Hh + .03), (1.0, .78, .34), 34 * min(1, k * 1.6), .12, group='l'); light('AREA', (0, 0, Hh - .02), (1.0, .80, .40), 30 * min(1, k * 1.6), .7, rot=(math.pi, 0, 0), group='l')
    camera((0, -3.4, 1.55), (0, .0, .40), 62, 720, 640)
if __name__ == '__main__':
    w, sc, sm = sys.argv[1], float(sys.argv[2]), int(sys.argv[3]); A = ((.3, .36, .5), .05)
    if w == 'leaf': build_leaf(); render('out/LEAF.exr', ['l'], sm, sc, A)
    if w == 'wall': build_wall(); render('out/WALL.exr', ['l'], sm, sc, A)
    if w == 'chest':
        for i in [int(x) for x in sys.argv[4].split(',')]: build_chest(i / 9); render('out/CHEST_%d.exr' % i, ['l'], sm, sc, A)
