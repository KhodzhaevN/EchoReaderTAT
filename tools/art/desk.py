"""«Учёба»: a desk by the window, a green lamp."""
import sys; sys.path.insert(0, __import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from kit import *
def build(seed=7):
    s = reset(); rb = stone('ribs', '#9a8f80', '#6a6156', 1.6, False, deep=0.35); wl = stone('back', '#857a6c', '#564e45', 1.2, True, (0.62, 0.28), flat=True); lead = iron('lead', '#171615', 0.5); wd = wood('oak', '#22130b', '#5e3a1f'); wd2 = wood('oak2', '#1d110a', '#4b2d18', axis='Y'); brass = gold('brass', '#d3a24a', 0.24); gd = gold()
    top = wood('top', '#2a160c', '#7a4722', axis='X', rough=0.30, coat=0.35)
    Y1 = 1.75; win = arch_points(1.06, 1.95, 0.72, 16); window_wall(Y1, 7, 4.2, win, wl, rb, lead, 1.02, (-0.36, 0.36), 4, 0.42, 0.06)
    bk = Books(seed)
    for sd in (-1, 1):
        x = sd * 1.42
        # bookcases on both sides of the window, facing us
        for i in range(4): box('bd', (x + sd * 0.55, 1.42, 0.62 + i * 0.44), (1.3, 0.34, 0.035), wd, 0.008)
        box('up', (x - sd * 0.08, 1.42, 1.3), (0.05, 0.36, 2.6), wd, 0.01); box('bkk', (x + sd * 0.55, 1.58, 1.3), (1.3, 0.02, 2.6), wd2)
        for i in range(4):
            y = 1.42; xx = x + sd * 0.02; r = bk.r
            while abs(xx - x) < 1.1:
                w = r.uniform(0.028, 0.062); h = r.uniform(0.24, 0.37) if r.random() > .1 else 0.2; m = r.choice(bk.mats)
                if r.random() < 0.07: xx += sd * r.uniform(.05, .16); continue
                box('b', (xx + sd * w / 2, y - 0.04, 0.64 + i * 0.44 + h / 2), (w, 0.22, h), m, w * 0.16, rot=(0, r.choice([0, 0, 0, 0.06]) , 0))
                if r.random() < .5: box('g', (xx + sd * w / 2, y - 0.1515, 0.64 + i * 0.44 + h * .84), (w * .86, .004, .007), bk.gilt)
                xx += sd * (w + 0.0015)
    # the desk: a thick top with a leather field and a gold line
    D = 0.78; box('desk', (0, 0.10, D - 0.03), (2.5, 1.02, 0.06), top, 0.016, seg=3)
    le = M('leather'); o = le.obj(); n = le.n('ShaderNodeTexVoronoi'); n.inputs['Scale'].default_value = 110; le.l(o, n.inputs['Vector']); le.set(base=hexc('#173a2e'), rough=0.5, coat=0.1); le.l(bump(le, n.outputs[0], 0.25, 0.002), le.b.inputs['Normal'])
    box('field', (0.02, 0.02, D + 0.0005), (1.5, 0.66, 0.004), le.m, 0.001)
    for (cx, cy, w, h) in [(0.02, 0.02 - .31, 1.44, .006), (0.02, 0.02 + .31, 1.44, .006), (0.02 - .72, .02, .006, .626), (0.02 + .72, .02, .006, .626)]: box('gl', (cx, cy, D + .003), (w, h, .001), gd)
    box('front', (0, -.38, .36), (2.5, .05, .72), wood('front', '#22110a', '#5f3417', axis='X'), .01); box('dark', (0, -1.0, -.02), (5, 2.4, .04), plain('dk', '#120c09', .9))
    # the lamp: brass foot and stem, a green glass shade
    L = Vector((-0.50, 0.33, D)); lathe('foot', [(0, 0), (0.115, 0), (0.115, .012), (.10, .022), (.045, .032), (.022, .05), (.016, .08), (.014, .30), (.020, .315), (.012, .33), (.010, .40), (0, .40)], brass, 44, L)
    for sd in (-1, 1): tube('yoke', [(L.x, L.y, L.z + .40), (L.x + sd * .10, L.y, L.z + .425), (L.x + sd * .195, L.y, L.z + .40)], .007, brass)
    sh = bpy.data.meshes.new('shade'); prof = [(.088, 0), (.084, .030), (.070, .060), (.045, .084), (.012, .094), (-.022, .092), (-.055, .074), (-.078, .044), (-.090, .004)]; q = 26; vs = []; fs = []
    for i in range(q + 1):
        u = i / q * 2 - 1; x = .205 * u; k = 1 - .16 * max(0, abs(u) - .86) / .14
        for (y, z) in prof: vs.append((x, y * k, z * k))
    m = len(prof)
    for i in range(q):
        for j in range(m - 1): fs.append((i * m + j, i * m + j + 1, (i + 1) * m + j + 1, (i + 1) * m + j))
    fs += [tuple(range(m)), tuple(reversed(range(q * m, q * m + m)))]
    sh.from_pydata(vs, [], fs); sh.update(); so = bpy.data.objects.new('shade', sh); link(so); so.location = (L.x, L.y - .004, L.z + .365); so.rotation_euler = (math.radians(-9), 0, 0)
    for p in sh.polygons: p.use_smooth = True
    gg = M('glass').set(base=hexc('#0f5a3c'), rough=.07, coat=.9, emit=hexc('#12804f'), power=.62, spec=.6); gg.m['glow_group'] = 'torch'; sh.materials.append(gg.m); th = so.modifiers.new('t', 'SOLIDIFY'); th.thickness = .006
    bulb = lathe('bulb', [(0, -.028), (.018, -.02), (.026, 0), (.018, .02), (0, .028)], glow('bulbm', '#ffd08a', 14), 16, (L.x, L.y, L.z + .395)); bulb['group'] = 'torch'
    tube('chain', [(L.x + .09, L.y - .045, L.z + .37), (L.x + .09, L.y - .046, L.z + .25)], .0022, brass); lathe('ball', [(0, 0), (.006, .004), (.006, .01), (0, .014)], brass, 12, (L.x + .09, L.y - .046, L.z + .238))
    # an open notebook, a pen of old: a quill in its ink
    b = open_book('note', (0.03, -0.03, D + .012), (.205, .285), (0, 0, math.radians(-5)), page_mat(rows=13), plain('bcov', '#5a1d18', .5))
    ink = (0.33, 0.23, D + .004); lathe('well', [(0, 0), (.036, 0), (.038, .012), (.034, .03), (.020, .038), (.018, .048), (.022, .05), (.015, .05), (.014, .03), (0, .03)], M('inkg').set(base=hexc('#0e1524'), rough=.08, coat=1, spec=.7).m, 32, ink)
    fm = bpy.data.meshes.new('quill'); N = 30; vs = []; fs = []
    for i in range(N + 1):
        t = i / N; wv = .0 if t < .22 else .032 * math.sin(min(1, (t - .22) / .78) * math.pi) ** .55 * (1 - .25 * t); bend = .10 * t * t; z = .05 + .36 * t
        for sg, kk in ((-1, .72), (0, 0), (1, 1.0)): vs.append((bend + sg * wv * kk * .9, .012 * abs(sg) * (1 if t > .22 else 0), z - abs(sg) * wv * .55))
    for i in range(N): fs += [(i * 3, i * 3 + 1, i * 3 + 4, i * 3 + 3), (i * 3 + 1, i * 3 + 2, i * 3 + 5, i * 3 + 4)]
    fm.from_pydata(vs, [], fs); fm.update(); f = bpy.data.objects.new('quill', fm); link(f); f.location = (ink[0], ink[1], ink[2] - .01); f.rotation_euler = (math.radians(8), math.radians(14), math.radians(20)); fm.materials.append(plain('feather', '#ded6c4', .75, sheen=.4))
    for p in fm.polygons: p.use_smooth = True
    tube('shaft', [(ink[0], ink[1], ink[2] + .012), (ink[0] + .02, ink[1] - .004, ink[2] + .08)], .0028, plain('shaftm', '#cdbf9f', .5))
    # cards with words, in a fan
    cm = page_mat('cardm', rows=5); r = random.Random(4)
    for i in range(6): a = math.radians(-32 + i * 11 + r.uniform(-3, 3)); c = box('card', (.50 + .075 * math.sin(-a) + i * .006, -.17 + .05 * math.cos(a), D + .006 + i * .0016), (.095, .135, .0014), plain('cardw', '#f1e9d6', .8), .0005, rot=(0, 0, a))
    # books in a pile, a ribbon hangs from one
    z = D; pr = random.Random(12)
    for i in range(5): t = pr.uniform(.030, .052); w = .30 - i * .016; box('pl', (.79 + pr.uniform(-.012, .012), .30, z + t / 2), (w, .215, t), pr.choice(bk.mats), .006, rot=(0, 0, pr.uniform(-.16, .16))); box('pp', (.79, .30, z + t / 2), (w * .97, .205, t * .74), bk.paper, .002); z += t
    lathe('glassb', [(0, 0), (.045, 0), (.046, .006), (.040, .010)], wd, 30, (.80, .29, z)); 
    # an hourglass on the pile
    hg = M('hgl').set(base=(1, 1, 1), rough=.02, trans=1.0, ior=1.3).m; lathe('hour', [(.026, .012), (.034, .03), (.033, .05), (.018, .072), (.005, .082), (.018, .092), (.033, .114), (.034, .134), (.026, .152)], hg, 30, (.80, .29, z)); lathe('cap', [(0, .152), (.045, .152), (.046, .160), (0, .163)], wd, 30, (.80, .29, z))
    lathe('sand', [(0, .012), (.030, .03), (.026, .045), (0, .062)], plain('sandm', '#d9b06a', .9), 24, (.80, .29, z))
    for k in range(3): a = k * 2.094 + .4; tube('post', [(.80 + .04 * math.cos(a), .29 + .04 * math.sin(a), z + .006), (.80 + .04 * math.cos(a), .29 + .04 * math.sin(a), z + .156)], .0032, brass)
    # a cup of tea
    C = Vector((-0.50, -0.14, D + .004)); por = M('china').set(base=hexc('#e9e4da'), rough=.16, coat=.6).m
    lathe('saucer', [(0, 0), (.040, 0), (.075, .012), (.078, .014), (.045, .008), (0, .006)], por, 44, C); lathe('cup', [(0, .008), (.024, .008), (.026, .014), (.040, .030), (.047, .056), (.049, .066), (.046, .066), (.043, .054), (.036, .032), (0, .022)], por, 44, C)
    lathe('tea', [(0, .054), (.0435, .054)], M('team').set(base=hexc('#5a2408'), rough=.05, coat=1).m, 40, C); tube('handle', [(C.x - .045, C.y, C.z + .056), (C.x - .072, C.y, C.z + .052), (C.x - .074, C.y, C.z + .034), (C.x - .048, C.y, C.z + .022)], .0045, por, res=4); tube('rim', [(C.x + .0478 * math.cos(a * math.pi / 20), C.y + .0478 * math.sin(a * math.pi / 20), C.z + .0665) for a in range(40)], .0011, gd, cyclic=True)
    # light
    light('SUN', (0, 6, 6), (.55, .70, 1.0), 4.6, rot=(math.radians(-58), 0, math.radians(16)), group='moon', angle=.012); a = light('AREA', (0, Y1 + 1.6, 2.1), (.36, .52, 1.0), 190, 3.0, group='moon', size_y=3.0); a.rotation_euler = (math.radians(-90), 0, 0)
    light('SUN', (0, 6, 6), (1.0, .88, .70), 17, rot=(math.radians(-57), 0, math.radians(16)), group='day', angle=.02); a = light('AREA', (0, Y1 + 1.6, 2.1), (.86, .93, 1.0), 900, 3.0, group='day', size_y=3.0); a.rotation_euler = (math.radians(-90), 0, 0); a = light('AREA', (0, -2.2, 2.6), (1.0, .94, .84), 62, 2.2, group='day', size_y=1.8); aim(a, (0, .4, .8))
    for g, dx in (('torch', 0), ('torchB', .012)):
        a = light('AREA', (L.x + dx, L.y - .01, L.z + .372), (1.0, .70, .36), 15, .34, group=g, size_y=.07); light('POINT', (L.x + dx, L.y - .01, L.z + .40), (1.0, .68, .34), 2.2, .02, group=g)
        light('POINT', (L.x + .1 + dx, L.y - .5, L.z + 1.1), (.55, 1.0, .72), 2.0, .3, group=g); a = light('AREA', (-1.9, -.5, 1.9), (1.0, .62, .30), 20 + dx * 200, 1.1, group=g); aim(a, (.3, 1.2, 1.0))
    c = camera((0.02, -1.42, 1.50), (0.02, .62, 1.045), 29, 1080, 760, dof=1.72, fstop=5.0)
    print('чашка', spot(C + Vector((0, 0, .07))), 'лампа', spot(L + Vector((0, 0, .40))), 'окно', spot((-1.06, Y1, 1.02)), spot((1.06, Y1, 2.67)), 'страница', spot((.03, -.03, D + .02)))
AMB = dict(moon=((0.10, 0.17, 0.36), 0.12), day=((1.0, 0.94, 0.85), 0.75))
if __name__ == '__main__':
    build(); sc = float(sys.argv[1]); sm = int(sys.argv[2]); out = sys.argv[4]
    for w in sys.argv[3].split(','): render('%s_%s.exr' % (out, w), [w], sm, sc, AMB.get(w))
