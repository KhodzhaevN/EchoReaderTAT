"""«Каталог»: a round tower of books, gallery over gallery, the moon falls in through its eye."""
import sys; sys.path.insert(0, __import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from kit import *
def build(seed=21):
    s = reset(); R = 5.0; LV = 2.75; N = 14; r = random.Random(seed)
    rb = stone('ribs', '#9a8f80', '#6a6156', 1.0, False, deep=0.3); fl = stone('floor', '#6d645a', '#453f39', .8, True, (.9, .9), rough=.33, deep=.25, flat=True); wd = wood('oak', '#24140b', '#63401f'); wd2 = wood('oak2', '#1d110a', '#4b2d18'); ir = iron(); gd = gold('brass', '#cf9c45', .28)
    bk = Books(seed); H = Heap(); shelves = Heap(); gilt = Heap()
    a0, a1 = math.radians(-24), math.radians(204)
    def polar(rad, a, z): return (rad * math.cos(a), rad * math.sin(a), z)
    levels = 4
    for lv in range(levels):
        z0 = lv * LV
        # the cases between the piers: seven boards, books with their backs to us
        for b in range(N):
            b0 = a0 + (a1 - a0) * b / N; b1 = a0 + (a1 - a0) * (b + 1) / N; pad = .055
            for i in range(7):
                z = z0 + .22 + i * .335; m = (b0 + b1) / 2
                shelves.add(polar(R - .02, m, z - .016), (.34, (b1 - b0 - 2 * pad) * R + .02, .028), wd, (0, 0, m))
                if i == 6: continue
                a = b0 + pad + .008
                while a < b1 - pad - .006:
                    if r.random() < .018: a += r.uniform(.015, .05); continue
                    w = r.uniform(.026, .064); h = r.uniform(.19, .292); d = r.uniform(.17, .22); da = w / R
                    if a + da > b1 - pad: break
                    mm = r.choice(bk.mats); H.add(polar(R - .05 + (.22 - d) / 2, a + da / 2, z + h / 2), (d, w * .95, h), mm, (0, 0, a + da / 2))
                    if r.random() < .42: gilt.add(polar(R - .05 + (.22 - d) / 2 - d / 2 - .001, a + da / 2, z + h * (.82 if r.random() < .6 else .2)), (.003, w * .8, .009), bk.gilt, (0, 0, a + da / 2))
                    a += da
            shelves.add(polar(R + .17, (b0 + b1) / 2, z0 + 1.25), (.03, (b1 - b0) * R, 2.5), wd2, (0, 0, (b0 + b1) / 2))
        for b in range(N + 1):
            a = a0 + (a1 - a0) * b / N; p = polar(R - .16, a, 0); lathe('pier', [(.16, z0), (.16, z0 + .12), (.12, z0 + .18), (.105, z0 + .26), (.095, z0 + 2.1), (.115, z0 + 2.16), (.115, z0 + 2.22), (.19, z0 + 2.38), (.20, z0 + 2.45), (0, z0 + 2.45)], rb, 20, (p[0], p[1], 0))
        # the gallery: a ring of stone, a rail of iron and wood
        if lv > 0:
            me = bpy.data.meshes.new('ring'); vs = []; fs = []; q = 90; pr = [(R + .3, z0 - .30), (R - .62, z0 - .30), (R - .80, z0 - .20), (R - .86, z0 - .12), (R - .86, z0), (R + .3, z0)]
            for i in range(q + 1):
                a = a0 + (a1 - a0) * i / q
                for rr, zz in pr: vs.append(polar(rr, a, zz))
            k = len(pr)
            for i in range(q):
                for j in range(k): fs.append((i * k + j, i * k + (j + 1) % k, (i + 1) * k + (j + 1) % k, (i + 1) * k + j))
            me.from_pydata(vs, [], fs); me.update(); o = bpy.data.objects.new('ring', me); link(o); me.materials.append(rb); bmm = bmesh.new(); bmm.from_mesh(me); bmesh.ops.recalc_face_normals(bmm, faces=bmm.faces); bmm.to_mesh(me); bmm.free()
            tube('rail', [polar(R - .80, a0 + (a1 - a0) * i / 90, z0 + .92) for i in range(91)], .030, wd, res=4); tube('rail2', [polar(R - .80, a0 + (a1 - a0) * i / 90, z0 + .10) for i in range(91)], .014, ir); tube('rail3', [polar(R - .80, a0 + (a1 - a0) * i / 90, z0 + .80) for i in range(91)], .010, ir)
            bars = 150
            for i in range(bars + 1): a = a0 + (a1 - a0) * i / bars; tube('bal', [polar(R - .80, a, z0 + .10), polar(R - .80, a, z0 + .80)], .008, ir, res=2)
            for i in range(0, bars, 6):
                a = a0 + (a1 - a0) * (i + 3) / bars; c = Vector(polar(R - .80, a, z0 + .45)); e1 = Vector((-math.sin(a), math.cos(a), 0)); tube('oo', [tuple(c + e1 * (.11 * math.cos(t * math.pi / 10)) + Vector((0, 0, .11 * math.sin(t * math.pi / 10)))) for t in range(20)], .008, ir, cyclic=True, res=2)
    H.done('books'); shelves.done('boards'); gilt.done('gilt')
    # the wall behind the cases: one drum, no light comes through it
    me = bpy.data.meshes.new('drum'); vs = []; fs = []; q = 96
    for i in range(q): a = 2 * math.pi * i / q; vs += [polar(R + .30, a, -.2), polar(R + .30, a, levels * LV + .1)]
    for i in range(q): j = (i + 1) % q; fs.append((i * 2, j * 2, j * 2 + 1, i * 2 + 1))
    # (open behind the eye: the day's light comes from there)
    fs = [f for i, f in enumerate(fs) if not (math.radians(232) < 2 * math.pi * i / q < math.radians(308))]
    me.from_pydata(vs, [], fs); me.update(); o = bpy.data.objects.new('drum', me); link(o); me.materials.append(wd2)
    # the dome with its eye
    top = levels * LV; me = bpy.data.meshes.new('dome'); vs = []; fs = []; q = 64; kk = 18; eye = 1.15
    for j in range(kk + 1):
        t = j / kk; rr = R + .3 - (R + .3 - eye) * (1 - math.cos(t * math.pi / 2)); zz = top + 2.6 * math.sin(t * math.pi / 2)
        for i in range(q): a = 2 * math.pi * i / q; vs.append(polar(rr, a, zz))
    for j in range(kk):
        for i in range(q): fs.append((j * q + i, j * q + (i + 1) % q, (j + 1) * q + (i + 1) % q, (j + 1) * q + i))
    me.from_pydata(vs, [], fs); me.update(); o = bpy.data.objects.new('dome', me); link(o); me.materials.append(stone('vault', '#7d7468', '#57504a', .7, False, deep=.4))
    for p in me.polygons: p.use_smooth = True
    for i in range(12): a = 2 * math.pi * i / 12; tube('rb', [polar(R + .25 - (R + .25 - eye) * (1 - math.cos(t / 12 * math.pi / 2)), a, top + 2.55 * math.sin(t / 12 * math.pi / 2)) for t in range(13)], .07, rb)
    tube('eye', [polar(eye, t * math.pi / 30, top + 2.6) for t in range(60)], .11, rb, cyclic=True)
    for i in range(6): a = math.pi * i / 6; tube('ld', [polar(eye, a, top + 2.6), polar(eye, a + math.pi, top + 2.6)], .014, ir)
    tube('ld2', [polar(eye * .5, t * math.pi / 20, top + 2.6) for t in range(40)], .014, ir, cyclic=True)
    # the floor, a compass of brass in it, a round desk with a globe
    f = box('floor', (0, 1.5, -.05), (14, .1, 14), stone('fl2', '#6d645a', '#453f39', .8, True, (.9, .9), rough=.3, deep=.22)); f.rotation_euler = (math.pi / 2, 0, 0)
    for rr, w in ((1.9, .018), (2.0, .008), (1.15, .010)): tube('cmp', [polar(rr, t * math.pi / 40, .004) for t in range(80)], w, gd, cyclic=True, res=1)
    for i in range(16):
        a = math.pi * i / 8; l = 1.82 if i % 4 == 0 else 1.35 if i % 2 == 0 else 1.1; m2 = bpy.data.meshes.new('ray'); w = .13 if i % 4 == 0 else .07; m2.from_pydata([polar(.42, a - w, .006), polar(l, a, .006), polar(.42, a + w, .006), polar(.1, a, .006)], [], [(0, 1, 2, 3)]); o = bpy.data.objects.new('ray', m2); link(o); m2.materials.append(gd)
    G = (0, .0, 0); lathe('stand', [(0, 0), (.36, 0), (.36, .05), (.10, .12), (.07, .5), (.10, .62), (0, .62)], wd, 30, G); lathe('globe', [(.0 if k in (0, 24) else .46 * math.sin(math.pi * k / 24), 1.16 - .46 * math.cos(math.pi * k / 24)) for k in range(25)], None, 48, G)
    gm = M('globe'); o = gm.obj(); n = gm.n('ShaderNodeTexNoise'); n.inputs['Scale'].default_value = 2.6; n.inputs['Detail'].default_value = 7; gm.l(o, n.inputs['Vector']); gm.l(ramp(gm, n.outputs[0], [(.49, '#1f3f4f'), (.505, '#a98a4e'), (.62, '#7c5a2c')]), gm.b.inputs['Base Color']); gm.set(rough=.35, coat=.4); bpy.data.objects['globe'].data.materials.append(gm.m)
    tube('merid', [(.53 * math.cos(t * math.pi / 24), 0, 1.16 + .53 * math.sin(t * math.pi / 24)) for t in range(48)], .016, gd, cyclic=True); tube('horiz', [(.56 * math.cos(t * math.pi / 24), .56 * math.sin(t * math.pi / 24), 1.12) for t in range(48)], .022, wd, cyclic=True)
    # lamps at the piers
    gl = glow('lg', '#ffbe68', 20); lamps = []
    for lv in range(levels):
        for b in range(1, N, 2): a = a0 + (a1 - a0) * b / N; lamps.append(polar(R - .46, a, lv * LV + 1.75))
    for x, y, z in lamps:
        o = lathe('fl', [(0, -.06), (.035, -.03), (.045, .01), (.03, .05), (0, .085)], gl, 12, (x, y, z)); o['group'] = 'torch'; lathe('cupl', [(0, -.12), (.03, -.11), (.055, -.07), (.06, -.065)], gd, 16, (x, y, z)); d = Vector((x, y, 0)).normalized(); tube('hook', [(x, y, z - .12), (x + d.x * .12, y + d.y * .12, z - .15), (x + d.x * .24, y + d.y * .24, z - .05)], .010, gd)
        light('POINT', (x - d.x * .05, y - d.y * .05, z + .02), (1.0, .60, .26), 30, .05, group='torch')
        light('POINT', (x - d.x * .05 + .03, y - d.y * .05, z + .05), (1.0, .60, .26), 30 * r.uniform(.7, 1.3), .05, group='torchB')
    light('SUN', (0, 0, 20), (.55, .70, 1.0), 44, rot=(math.radians(-2.2), math.radians(1.2), 0), group='moon', angle=.02); light('AREA', (0, 0, top + 3.4), (.36, .52, 1.0), 2400, 2.6, group='moon')
    light('SUN', (0, 0, 20), (1.0, .88, .70), 60, rot=(math.radians(-2.2), math.radians(1.2), 0), group='day', angle=.03); light('AREA', (0, 0, top + 3.4), (.92, .95, 1.0), 4200, 2.6, group='day'); a = light('AREA', (0, -6.5, 6), (1.0, .94, .84), 900, 6, group='day'); aim(a, (0, 3, 3))
    camera((0, -5.6, 1.35), (0, 3.0, 3.15), 19.5, 1080, 760)
    print('лампы', len(lamps), 'глобус', spot((0, 0, 1.16)), 'глаз', spot((0, 0, top + 2.6)), 'книг', len(H.f) // 6)
AMB = dict(moon=((0.10, 0.17, 0.36), 0.10), day=((1.0, 0.94, 0.85), 0.5))
if __name__ == '__main__':
    build(); sc = float(sys.argv[1]); sm = int(sys.argv[2]); out = sys.argv[4]
    for w in sys.argv[3].split(','): render('%s_%s.exr' % (out, w), [w], sm, sc, AMB.get(w))
