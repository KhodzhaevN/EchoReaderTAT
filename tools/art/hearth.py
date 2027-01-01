"""«Книги»: a corner to read in — a fireplace, an armchair, one's own shelf."""
import sys; sys.path.insert(0, __import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from kit import *
def soft(name, loc, size, mat, bevel, rot=(0, 0, 0), sub=1):
    o = box(name, loc, size, mat, bevel, rot, seg=4); m = o.modifiers.new('s', 'SUBSURF'); m.render_levels = sub; return o
def build(seed=5):
    s = reset(); rb = stone('ribs', '#a5998a', '#756b5f', 1.6, False, deep=0.35); wl = stone('back', '#857a6c', '#564e45', 1.2, True, (0.62, 0.28)); brick = stone('brick', '#6b3a2a', '#3c2018', 2.0, True, (0.24, 0.085), deep=.6); lead = iron('lead', '#171615', .5); ir = iron(); wd = wood('oak', '#22130b', '#5e3a1f'); wd2 = wood('oak2', '#1d110a', '#4b2d18', axis='Y'); gd = gold(); brass = gold('brass', '#d3a24a', .24)
    Y = 1.6
    # the wall with a window on the right, the chimney breast in the middle
    win = arch_points(.52, 1.95, .62, 14, 1.72); wall_with_arch('back', 9, 4.4, win, .4, stone('back2', '#857a6c', '#564e45', 1.2, True, (0.62, 0.28), flat=True), Y + .2, .03, foot=1.05)
    tube('frame', [(1.72 - .54, Y, 1.05)] + [(1.72 + (x - 1.72) * 1.04, Y, z + .02) for x, z in win] + [(1.72 + .54, Y, 1.05)], .06, rb, res=4); box('sill', (1.72, Y - .03, 1.01), (1.42, .30, .08), rb, .02)
    tube('bar', [(1.72, Y + .18, 1.05), (1.72, Y + .18, 2.57)], .024, rb)
    for z in (1.35, 1.65, 1.95, 2.25): hw = .52 if z < 1.96 else .40; tube('ld', [(1.72 - hw, Y + .18, z), (1.72 + hw, Y + .18, z)], .007, lead)
    for x in (-.26, .26): tube('ld', [(1.72 + x, Y + .18, 1.05), (1.72 + x, Y + .18, 2.42)], .006, lead)
    # the fireplace: a hood of stone over an arched mouth
    X = -.25; W = .62; fa = arch_points(W, .62, .34, 14, X); hood = wall_with_arch('mouth', 1.86, 1.22, [(x - X, z) for x, z in fa], .46, stone('mant', '#a5998a', '#73695d', 1.4, False, deep=.35, flat=True), Y - .22, .03, foot=.0); hood.location.x = X
    tube('mframe', [(X - W - .06, Y - .46, 0)] + [(X + (x - X) * 1.10, Y - .46, z + .03) for x, z in fa] + [(X + W + .06, Y - .46, 0)], .045, rb, res=4)
    box('shelf', (X, Y - .30, 1.28), (2.12, .58, .10), wood('mantel', '#2a180d', '#75491f', axis='X'), .02); box('shelf2', (X, Y - .27, 1.20), (1.96, .48, .07), rb, .02)
    # the breast narrows upward
    me = bpy.data.meshes.new('breast'); a, b = .86, .62; me.from_pydata([(X - a, Y - .06, 1.33), (X + a, Y - .06, 1.33), (X + b, Y + .04, 3.6), (X - b, Y + .04, 3.6), (X - a, Y + .1, 1.33), (X + a, Y + .1, 1.33), (X + b, Y + .2, 3.6), (X - b, Y + .2, 3.6)], [], [(0, 1, 2, 3), (4, 0, 3, 7), (1, 5, 6, 2)]); me.update(); o = bpy.data.objects.new('breast', me); link(o); me.materials.append(wl)
    box('fb', (X, Y + .25, .5), (1.5, .04, 1.3), brick); box('fl', (X - W - .03, Y + .0, .5), (.04, .5, 1.3), brick); box('fr', (X + W + .03, Y + .0, .5), (.04, .5, 1.3), brick); box('ft', (X, Y, 1.02), (1.5, .5, .04), brick)
    box('hearth', (X, Y - .62, .03), (2.0, .62, .06), rb, .015)
    # logs on iron dogs, embers under them
    bark = wood('bark', '#150c07', '#4a2f1c', axis='X', rough=.9, coat=0, ring=14); r = random.Random(2)
    for (x, y, z, l, rr, ry, rz) in [(X - .02, Y - .02, .17, .80, .062, 0, .05), (X + .03, Y - .16, .16, .74, .055, .03, -.10), (X, Y - .08, .27, .66, .050, -.05, .18), (X - .06, Y - .09, .35, .50, .042, .22, -.25)]:
        lathe('log', [(0, -l / 2), (rr, -l / 2), (rr * 1.03, 0), (rr * .97, l / 2), (0, l / 2)], bark, 18, (x, y, z), (0, math.pi / 2 + ry, rz))
    for x in (-.30, .30): tube('dog', [(X + x, Y + .1, .10), (X + x, Y - .30, .10), (X + x, Y - .32, .30)], .014, ir); lathe('dk', [(0, 0), (.022, .01), (.022, .03), (0, .045)], brass, 14, (X + x, Y - .32, .30))
    em = M('ember').set(base=(0, 0, 0), emit=(1.0, .22, .03), power=5); nn = em.n('ShaderNodeTexNoise'); nn.inputs['Scale'].default_value = 24; em.l(em.obj(), nn.inputs['Vector']); em.l(ramp(em, nn.outputs[0], [(.42, (.01, .004, .002)), (.72, (1.0, .30, .05))]), em.b.inputs['Emission Color']); em.m['glow_group'] = 'torch'
    for i in range(70): a = r.uniform(.016, .034); o = box('em', (X + r.uniform(-.40, .40), Y - .08 + r.uniform(-.14, .14), .07 + r.uniform(0, .05)), (a, a, a * .8), em.m, .006, rot=(r.random(), r.random(), r.random()))
    # on the mantel: a clock, candlesticks, a few of one's own books, a small ship
    M0 = 1.33; box('clock', (X, Y - .30, M0 + .12), (.20, .11, .24), wd, .012); lathe('dial', [(0, 0), (.075, 0), (.078, .006), (.082, .004), (.082, -.004)], plain('dial', '#eadfc6', .5), 40, (X, Y - .358, M0 + .135), (math.pi / 2, 0, 0)); tube('drim', [(X + .08 * math.cos(t * math.pi / 20), Y - .365, M0 + .135 + .08 * math.sin(t * math.pi / 20)) for t in range(40)], .006, brass, cyclic=True)
    tube('h1', [(X, Y - .368, M0 + .135), (X + .030, Y - .368, M0 + .165)], .0032, ir); tube('h2', [(X, Y - .368, M0 + .135), (X - .014, Y - .368, M0 + .195)], .0026, ir); me = bpy.data.meshes.new('roof'); me.from_pydata([(-.13, -.07, 0), (.13, -.07, 0), (.13, .07, 0), (-.13, .07, 0), (0, -.07, .09), (0, .07, .09)], [], [(0, 1, 4), (1, 2, 5, 4), (2, 3, 5), (3, 0, 4, 5)]); me.update(); o = bpy.data.objects.new('roof', me); link(o); o.location = (X, Y - .30, M0 + .24); me.materials.append(wd)
    wax = M('wax').set(base=hexc('#efe2c4'), rough=.5, sss=.3).m; cand = []
    for x, h in ((-.46, .17), (-.60, .12), (.46, .14)): lathe('stick', [(0, 0), (.045, 0), (.045, .008), (.012, .02), (.010, .07), (.022, .085), (.026, .095), (0, .095)], brass, 28, (X + x, Y - .32, M0)); lathe('cn', [(0, .09), (.0125, .09), (.0125, .09 + h), (.008, .095 + h), (0, .094 + h)], wax, 20, (X + x, Y - .32, M0)); cand.append((X + x, Y - .32, M0 + .10 + h))
    bk = Books(seed); xx = X + .58
    for i in range(7): w = r.uniform(.026, .05); h = r.uniform(.17, .24); box('mb', (xx + w / 2, Y - .28, M0 + h / 2), (w, .16, h), r.choice(bk.mats), w * .18); xx += w + .002
    # the bookcase on the left
    for i in range(7): box('bd', (-2.05, Y - .12, .06 + i * .40), (1.55, .32, .034), wd, .008)
    for x in (-2.84, -1.28): box('up', (x, Y - .12, 1.26), (.05, .34, 2.52), wd, .01)
    box('bkk', (-2.05, Y + .03, 1.26), (1.55, .02, 2.52), wd2); box('corn', (-2.05, Y - .13, 2.54), (1.70, .40, .08), wd, .02)
    for i in range(6):
        x = -2.80
        while x < -1.34:
            if r.random() < .035: x += r.uniform(.05, .16); continue
            w = r.uniform(.026, .060); h = r.uniform(.22, .335); mm = r.choice(bk.mats); box('b', (x + w / 2, Y - .15, .08 + i * .40 + h / 2), (w, .21, h), mm, w * .16, rot=(0, .05 if r.random() < .06 else 0, 0))
            if r.random() < .5: box('g', (x + w / 2, Y - .2565, .08 + i * .40 + h * .84), (w * .86, .004, .007), bk.gilt)
            x += w + .0015
    # an armchair of old leather, turned to the fire
    lm = M('hide'); o = lm.obj(); n = lm.n('ShaderNodeTexVoronoi'); n.inputs['Scale'].default_value = 70; lm.l(o, n.inputs['Vector']); n2 = lm.n('ShaderNodeTexNoise'); n2.inputs['Scale'].default_value = 4; lm.l(o, n2.inputs['Vector']); lm.l(ramp(lm, n2.outputs[0], [(.3, '#4a1712'), (.7, '#7d2c1e')]), lm.b.inputs['Base Color']); lm.set(rough=.38, coat=.25); lm.l(bump(lm, n.outputs[0], .22, .003), lm.b.inputs['Normal'])
    root = bpy.data.objects.new('chair', None); link(root); root.location = (1.28, .36, 0); root.rotation_euler = (0, 0, math.radians(38)); parts = []
    # (the chair looks along -X of its own: toward the hearth)
    parts += [soft('seat', (0, 0, .34), (.66, .62, .22), lm.m, .07), soft('cush', (-.03, 0, .47), (.62, .56, .15), lm.m, .065), soft('back', (.33, 0, .78), (.20, .66, .86), lm.m, .085, rot=(0, .16, 0)), soft('pad', (.21, 0, .80), (.13, .50, .62), lm.m, .06, rot=(0, .16, 0))]
    for sd in (-1, 1): parts += [soft('arm', (-.02, sd * .36, .50), (.66, .15, .20), lm.m, .07), soft('side', (0, sd * .36, .33), (.62, .12, .36), lm.m, .05), soft('wing', (.215, sd * .335, .90), (.27, .11, .56), lm.m, .05, rot=(0, .16, sd * .06))]
    for x in (-.28, .28):
        for sd in (-1, 1): parts.append(lathe('leg', [(0, 0), (.018, 0), (.030, .10), (.034, .23), (0, .23)], wd, 18, (x, sd * .28, 0)))
    bt = []; 
    for i in range(3):
        for j in range(3 + i % 2): bt.append(lathe('btn', [(0, 0), (.014, .002), (.010, .010), (0, .012)], lm.m, 14, (.135 + .05 * i * .55, (j - (2 + i % 2) / 2) * .13, .64 + i * .15), (0, -math.pi / 2 + .16, 0)))
    parts += bt
    b = open_book('left', (-.06, .05, .565), (.155, .215), (0, 0, math.radians(70)), page_mat(rows=11), plain('bcov', '#1d3b35', .5)); parts.append(b)
    for p in parts: p.parent = root
    # a small table with a pile and a cup, a rug
    T = (.62, -.32); lathe('tab', [(0, .0), (.16, 0), (.15, .02), (.03, .06), (.022, .44), (.05, .50), (.235, .505), (.24, .53), (0, .53)], wd, 44, (T[0], T[1], 0)); z = .53
    for i in range(3): t = r.uniform(.03, .045); box('pl', (T[0] + .03, T[1] + .02, z + t / 2), (.24 - i * .02, .17, t), r.choice(bk.mats), .006, rot=(0, 0, .3 + r.uniform(-.3, .3))); z += t
    por = M('china').set(base=hexc('#e9e4da'), rough=.16, coat=.6).m; C = (T[0] - .12, T[1] - .09, .532); lathe('sau', [(0, 0), (.035, 0), (.062, .010), (.040, .006), (0, .005)], por, 40, C); lathe('cup', [(0, .006), (.020, .006), (.034, .026), (.040, .055), (.037, .055), (.030, .026), (0, .016)], por, 40, C); lathe('tea', [(0, .046), (.0365, .046)], plain('team', '#5a2408', .06), 36, C)
    cp = M('rug'); o = cp.obj(); n = cp.n('ShaderNodeTexNoise'); n.inputs['Scale'].default_value = 90; cp.l(o, n.inputs['Vector']); ln = cp.n('ShaderNodeVectorMath', operation='LENGTH'); cp.l(o, ln.inputs[0]); wob = cp.n('ShaderNodeMath', operation='MULTIPLY_ADD'); cp.l(n.outputs[0], wob.inputs[0]); wob.inputs[1].default_value = .02; cp.l(ln.outputs['Value'], wob.inputs[2])
    rr = ramp(cp, wob.outputs[0], [(.0, '#8d3a26'), (.26, '#8d3a26'), (.27, '#c19a52'), (.31, '#c19a52'), (.32, '#1e3348'), (.50, '#1e3348'), (.51, '#c19a52'), (.55, '#6b1d18'), (.84, '#6b1d18'), (.85, '#c19a52'), (.89, '#c19a52'), (.90, '#1e3348'), (1.0, '#1e3348')]); cp.l(rr, cp.b.inputs['Base Color']); cp.set(rough=.95, sheen=.3); cp.l(bump(cp, n.outputs[0], .6, .01), cp.b.inputs['Normal'])
    me = bpy.data.meshes.new('rug'); bm = bmesh.new(); bmesh.ops.create_cone(bm, cap_ends=True, segments=90, radius1=1.0, radius2=.985, depth=.018); bm.to_mesh(me); bm.free(); o = bpy.data.objects.new('rug', me); link(o); o.location = (.35, .02, .010); o.scale = (1.5, .95, 1); me.materials.append(cp.m)
    fl = box('floor', (0, 0, -.05), (9, .1, 7), wood('boards', '#2a180e', '#6b4526', axis='X', rough=.35, coat=.3)); fl.rotation_euler = (math.pi / 2, 0, 0)
    for i in range(-14, 12): box('gap', (0, i * .17, .0005), (9, .006, .001), plain('gapm', '#0c0705', .9))
    # light
    light('SUN', (0, 6, 6), (.55, .70, 1.0), 6, rot=(math.radians(-52), 0, math.radians(-24)), group='moon', angle=.012); a = light('AREA', (1.72, Y + 1.4, 2.0), (.36, .52, 1.0), 260, 1.6, group='moon', size_y=2.2); a.rotation_euler = (math.radians(-90), 0, 0)
    light('SUN', (0, 6, 6), (1.0, .88, .70), 30, rot=(math.radians(-52), 0, math.radians(-24)), group='day', angle=.02); a = light('AREA', (1.72, Y + 1.4, 2.0), (.90, .95, 1.0), 420, 1.6, group='day', size_y=2.2); a.rotation_euler = (math.radians(-90), 0, 0); a = light('AREA', (-.5, -3.0, 2.7), (1.0, .94, .84), 190, 2.6, group='day', size_y=2.0); aim(a, (0, 1, .9))
    for g, dx, k in (('torch', -.10, 1.0), ('torchB', .12, 1.0)):
        light('POINT', (X + dx, Y - .12, .42), (1.0, .46, .14), 50, .10, group=g); light('POINT', (X - dx * 1.4, Y - .30, .34), (1.0, .42, .12), 62, .12, group=g); a = light('AREA', (-.2 + dx, -1.5, 1.9), (1.0, .50, .20), 46, 1.2, group=g); aim(a, (-.9, 1.5, 1.3)); light('POINT', (.3 + dx, .2, .75), (1.0, .48, .16), 9, .3, group=g)
        for c in cand: light('POINT', (c[0] + dx * .05, c[1], c[2] + .03), (1.0, .60, .26), 5.0, .012, group=g)
    camera((.18, -2.95, 1.12), (.10, 1.4, 1.17), 30, 1080, 760, dof=4.1, fstop=4.0)
    print('огонь', spot((X, Y - .10, .20)), spot((X, Y - .10, .78)), 'края', spot((X - .34, Y - .1, .2)), spot((X + .34, Y - .1, .2)), 'свечи', [spot(c) for c in cand], 'окно', spot((1.72 - .52, Y + .18, 1.05)), spot((1.72 + .52, Y + .18, 2.57)), 'чашка', spot((C[0], C[1], C[2] + .06)))
AMB = dict(moon=((0.10, 0.17, 0.36), 0.34), day=((1.0, 0.94, 0.85), 0.7))
if __name__ == '__main__':
    build(); sc = float(sys.argv[1]); sm = int(sys.argv[2]); out = sys.argv[4]
    for w in sys.argv[3].split(','): render('%s_%s.exr' % (out, w), [w], sm, sc, AMB.get(w))
