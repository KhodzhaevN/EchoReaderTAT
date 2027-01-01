"""The medals: rims of five metals in eight shapes, the enamel's light, laurels for the rarest."""
import sys; sys.path.insert(0, __import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from kit import *
def poly(pts, r, seg=7):
    """Corners rounded as the app rounds them: a quadratic bend between the points [r] away."""
    out = []; n = len(pts)
    for i in range(n):
        a, b, c = pts[i - 1], pts[i], pts[(i + 1) % n]
        def toward(q): dx, dy = q[0] - b[0], q[1] - b[1]; L = math.hypot(dx, dy); k = min(r / L, .5); return (b[0] + dx * k, b[1] + dy * k)
        s, e = toward(a), toward(c)
        for j in range(seg + 1): t = j / seg; out.append(((1 - t) ** 2 * s[0] + 2 * t * (1 - t) * b[0] + t * t * e[0], (1 - t) ** 2 * s[1] + 2 * t * (1 - t) * b[1] + t * t * e[1]))
    return out
def ring(n, start, rad): return [(50 + rad(i) * math.cos(start + 2 * math.pi * i / n), 50 + rad(i) * math.sin(start + 2 * math.pi * i / n)) for i in range(n)]
def bez(segs, n=16):
    out = [segs[0][0]]
    for s in segs:
        for j in range(1, n + 1):
            t = j / n
            if len(s) == 2: out.append(tuple(a + (b - a) * t for a, b in zip(*s)))
            elif len(s) == 3: out.append(tuple((1 - t) ** 2 * a + 2 * t * (1 - t) * b + t * t * c for a, b, c in zip(*s)))
            else: out.append(tuple((1 - t) ** 3 * a + 3 * t * (1 - t) ** 2 * b + 3 * t * t * (1 - t) * c + t ** 3 * d for a, b, c, d in zip(*s)))
    return out[:-1]
H = -math.pi / 2
SHAPES = dict(HEX=poly(ring(6, H, lambda i: 42), 9), ROUND=[(50 + 39 * math.cos(2 * math.pi * i / 96), 50 + 39 * math.sin(2 * math.pi * i / 96)) for i in range(96)], STAR=poly(ring(24, H, lambda i: 43 if i % 2 == 0 else 37), 4, 5),
    GEM=poly([(30, 11), (70, 11), (89, 38), (50, 90), (11, 38)], 5), BOOK=poly([(17, 10), (83, 10), (83, 90), (17, 90)], 9),
    SHIELD=bez([((50, 8), (60, 15), (73, 18), (86, 17)), ((86, 17), (89, 48), (80, 77), (50, 92)), ((50, 92), (20, 77), (11, 48), (14, 17)), ((14, 17), (27, 18), (40, 15), (50, 8))]),
    CREST=bez([((27, 11), (73, 11)), ((73, 11), (75, 25), (89, 27)), ((89, 27), (89, 73)), ((89, 73), (75, 75), (73, 89)), ((73, 89), (27, 89)), ((27, 89), (25, 75), (11, 73)), ((11, 73), (11, 27)), ((11, 27), (25, 25), (27, 11))], 12),
    FLAME=bez([((52, 5), (56, 21), (72, 23), (79, 38)), ((79, 38), (91, 65), (76, 93), (50, 93)), ((50, 93), (24, 93), (9, 65), (21, 38)), ((21, 38), (25, 29), (33, 27), (35, 19)), ((35, 19), (43, 20), (50, 14), (52, 5))]))
METAL = dict(COMMON=('#b06a35', .34, '#3a1c0c'), RARE=('#c3ccd4', .20, '#2a333c'), EPIC=('#e3ab3a', .20, '#4a2a06'), LEGEND=('#f0955e', .18, '#5a1418'), PLATINUM=('#cfe9f2', .12, '#2b3560'), LOCKED=('#4d5053', .62, '#1c1e20'))
def loft(name, pts, prof, mat, cap=False):
    """Copies of the outline, smaller and higher, sewn together; x right, y down in the field of 100 — z up in the workshop."""
    me = bpy.data.meshes.new(name); vs = []; fs = []; n = len(pts)
    for k, h in prof:
        for x, y in pts: vs.append(((50 + (x - 50) * k) / 100 - .5, h, .5 - (50 + (y - 50) * k) / 100))
    for j in range(len(prof) - 1):
        for i in range(n): fs.append((j * n + i, j * n + (i + 1) % n, (j + 1) * n + (i + 1) % n, (j + 1) * n + i))
    if cap: vs.append((0, prof[-1][1], 0)); c = len(vs) - 1; j = len(prof) - 1; fs += [(j * n + i, j * n + (i + 1) % n, c) for i in range(n)]
    me.from_pydata(vs, [], fs); me.update(); o = bpy.data.objects.new(name, me); link(o); bm = bmesh.new(); bm.from_mesh(me); bmesh.ops.recalc_face_normals(bm, faces=bm.faces); bm.to_mesh(me); bm.free()
    for p in me.polygons: p.use_smooth = True
    me.materials.append(mat); return o
def sky():
    w = bpy.context.scene.world; t = w.node_tree; bg = t.nodes.get('Background'); c = t.nodes.new('ShaderNodeTexCoord'); s = t.nodes.new('ShaderNodeSeparateXYZ'); m = t.nodes.new('ShaderNodeMapRange'); r = t.nodes.new('ShaderNodeValToRGB'); t.links.new(c.outputs['Generated'], s.inputs[0]); t.links.new(s.outputs[2], m.inputs[0]); m.inputs[1].default_value = -1; m.inputs[2].default_value = 1; t.links.new(m.outputs[0], r.inputs[0]); t.links.new(r.outputs[0], bg.inputs[0])
    e = r.color_ramp.elements; e[0].position = 0; e[0].color = (.015, .012, .012, 1); e[1].position = 1; e[1].color = (1.0, .98, .95, 1)
    for p, c in ((.40, (.05, .035, .03, 1)), (.50, (.55, .40, .28, 1)), (.56, (.16, .15, .17, 1)), (.78, (.35, .38, .45, 1)), (.86, (1.3, 1.25, 1.2, 1))): x = e.new(p); x.color = c
    bg.inputs[1].default_value = .9
def stage():
    s = reset(); sky(); a = light('AREA', (-1.0, -1.6, 1.3), (1.0, .96, .90), 26, .7, group='l'); aim(a, (0, 0, 0)); a = light('AREA', (1.3, -1.2, -.2), (1.0, .80, .60), 9, .5, group='l'); aim(a, (0, 0, 0)); c = camera((0, -5, 0), (0, 0, 0), 50, 360, 360); c.data.type = 'ORTHO'; c.data.ortho_scale = 1.0; return s
RIM = [(1.0, .03), (1.0, -.010), (.992, -.030), (.975, -.043), (.955, -.046), (.938, -.038), (.930, -.026), (.920, -.024), (.908, -.030), (.892, -.042), (.876, -.040), (.862, -.026), (.855, .0), (.855, .03)]
def go(kind, shape, sm, sc):
    s = stage(); pts = SHAPES[shape]; w = s.world.node_tree.nodes.get('Background'); keep = w.inputs[1].default_value
    if kind == 'FACE':
        en = M('enamel').set(base=(.62, .62, .62), rough=.10, coat=1.0, spec=.6).m; dark = plain('rimd', '#202020', .5); loft('rim', pts, RIM, dark); loft('face', pts, [(.87, .0), (.80, .006), (.60, .004), (.34, -.006), (.12, -.010)], en, cap=True)
    else:
        col, ro, eng = METAL[kind]; m = M('metal'); m.set(base=hexc(col), metal=1.0 if kind != 'LOCKED' else .55, rough=ro); n = m.n('ShaderNodeTexNoise'); n.inputs['Scale'].default_value = 60; m.l(m.obj(), n.inputs['Vector']); m.l(bump(m, n.outputs[0], .10 if kind != 'LOCKED' else .35, .004), m.b.inputs['Normal']); loft('rim', pts, RIM, m.m)
        # a chain of small beads in the groove
        if kind in ('EPIC', 'LEGEND', 'PLATINUM'):
            L = [0]; q = [(50 + (x - 50) * .925, 50 + (y - 50) * .925) for x, y in pts]; q.append(q[0])
            for a, b in zip(q, q[1:]): L.append(L[-1] + math.hypot(a[0] - b[0], a[1] - b[1]))
            N = int(L[-1] / 2.6); i = 0
            for k in range(N):
                d = (k + .5) / N * L[-1]
                while L[i + 1] < d: i += 1
                t = (d - L[i]) / (L[i + 1] - L[i]); x = q[i][0] + (q[i + 1][0] - q[i][0]) * t; y = q[i][1] + (q[i + 1][1] - q[i][1]) * t; lathe('bd', [(0, -.009), (.006, -.007), (.009, 0), (.006, .007), (0, .009)], m.m, 12, (x / 100 - .5, -.030, .5 - y / 100))
    s.render.film_transparent = True; render('out/medal/%s_%s.exr' % (kind, shape), ['l'], sm, sc, None if False else ((0, 0, 0), 0))
def laurel(kind, sm, sc):
    s = stage(); col, ro, _ = METAL[kind]; m = M('metal').set(base=hexc(col), metal=1.0, rough=ro + .06).m
    for sd in (-1, 1):
        tube('stem', [(sd * .425 * math.cos(math.radians(a)), .02, .425 * math.sin(math.radians(a))) for a in range(-82, 62, 4)], .006, m, taper=[1 - i * .018 for i in range(36)])
        for i in range(12):
            a = math.radians(-76 + i * 11.6)
            for out in (0, 1):
                L = .108 - i * .0038; b = a + (.52 if out == 0 else 1.02) if True else 0; c = (.425 * math.cos(a), .425 * math.sin(a)); d = a + math.pi / 2 + (-.62 if out else .55); me = bpy.data.meshes.new('leaf'); vs = []; fs = []; S = 9
                for j in range(S + 1):
                    t = j / S; wv = .25 * L * math.sin(math.pi * t ** .8) + (.002 if j in (0, S) else 0)
                    for u, lift in ((-1, .0), (0, -.016 * math.sin(math.pi * t)), (1, .0)): X = c[0] + math.cos(d) * L * t - math.sin(d) * wv * u; Z = c[1] + math.sin(d) * L * t + math.cos(d) * wv * u; vs.append((sd * X, .005 + lift - .010 * out, Z))
                for j in range(S): fs += [(j * 3, j * 3 + 1, j * 3 + 4, j * 3 + 3), (j * 3 + 1, j * 3 + 2, j * 3 + 5, j * 3 + 4)]
                me.from_pydata(vs, [], fs); me.update(); o = bpy.data.objects.new('leaf', me); link(o); me.materials.append(m); so = o.modifiers.new('s', 'SOLIDIFY'); so.thickness = .006
    render('out/medal/%s_LAUREL.exr' % kind, ['l'], sm, sc, ((0, 0, 0), 0))
if __name__ == '__main__':
    os.makedirs('out/medal', exist_ok=True); sm, sc = int(sys.argv[1]), float(sys.argv[2])
    for w in sys.argv[3].split(','): k, sh = w.split(':'); laurel(k, sm, sc) if sh == 'LAUREL' else go(k, sh, sm, sc)
