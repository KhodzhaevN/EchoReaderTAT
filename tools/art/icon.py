"""The sign on the phone's screen: a cloth book that stands ajar like a door, and the light comes out of it.

    python icon.py 64 1.0     # samples, share of the full size → out/ICON.exr (the book), then: python icon_pack.py
"""
import sys; sys.path.insert(0, __import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from kit import *
sm = int(sys.argv[1]) if len(sys.argv) > 1 else 32; sc = float(sys.argv[2]) if len(sys.argv) > 2 else 0.5
s = reset(); W, H, D = .66, .90, .15; A = math.radians(-40)

def cloth(name, color):
    mm = M(name); o = mm.obj(); wv = []
    for axis in (0, 2):
        w = mm.n('ShaderNodeTexWave', wave_type='BANDS', bands_direction='X' if axis == 0 else 'Z'); w.inputs['Scale'].default_value = 42; w.inputs['Distortion'].default_value = 1.2; w.inputs['Detail'].default_value = 2; mm.l(o, w.inputs['Vector']); wv.append(w.outputs[1])
    mul = mm.n('ShaderNodeMath', operation='MULTIPLY'); mm.l(wv[0], mul.inputs[0]); mm.l(wv[1], mul.inputs[1]); c = hexc(color)
    n = mm.n('ShaderNodeTexNoise'); n.inputs['Scale'].default_value = 5; n.inputs['Detail'].default_value = 5; mm.l(o, n.inputs['Vector'])
    mm.l(ramp(mm, n.outputs[0], [(.30, tuple(x * .70 for x in c)), (.72, c)]), mm.b.inputs['Base Color']); mm.set(rough=.58, sheen=.25); mm.l(bump(mm, mul.outputs[0], .22, .004), mm.b.inputs['Normal']); return mm.m

red = cloth('red', '#a3121c'); inner = plain('inner', '#7a4a26', .8); au = gold('au', '#f0b548', .24)
# the edges of the pages: thin lines along the block
pm = M('edge'); o = pm.obj(); w = pm.n('ShaderNodeTexWave', wave_type='BANDS', bands_direction='Y'); w.inputs['Scale'].default_value = 26; w.inputs['Distortion'].default_value = .5; pm.l(o, w.inputs['Vector']); pm.l(ramp(pm, w.outputs[1], [(.1, '#b89a66'), (.8, '#f3e4bd')]), pm.b.inputs['Base Color']); pm.set(rough=.85)
pages = pm.m; lm = M('light'); lo = lm.obj(); ls = lm.n('ShaderNodeSeparateXYZ'); lm.l(lo, ls.inputs[0]); lr = lm.n('ShaderNodeMapRange'); lr.inputs[1].default_value = -.32; lr.inputs[2].default_value = .32; lm.l(ls.outputs[0], lr.inputs[0])
lm.l(ramp(lm, lr.outputs[0], [(.42, '#ffe2a6'), (.80, '#ffc155'), (1.0, '#ff8f22')]), lm.b.inputs['Emission Color']); lm.set(base=(0, 0, 0), power=2.3); lightp = lm.m

# the back board, the block, the spine; the first page is light itself
box('back', (W / 2 + .004, D + .020, H / 2), (W + .05, .034, H + .05), red, .010)
box('block', (W / 2 - .012, D / 2 + .004, H / 2), (W - .03, D - .004, H - .035), pages, .004)
box('page', (W / 2 - .010, -.0012, H / 2), (W - .045, .002, H - .050), lightp)
lathe('spine', [(D * .60, -.025), (D * .60, H + .025)], red, 48, loc=(-.006, D / 2 + .006, 0), scale=(.62, 1, 1))
for z in (.10, .22, .68, .80): lathe('band', [(D * .60 + .004, z * H - .006), (D * .60 + .010, z * H), (D * .60 + .004, z * H + .006)], au, 48, loc=(-.006, D / 2 + .006, 0), scale=(.62, 1, 1))

# the cover turns about its hinge like a leaf of a door
piv = bpy.data.objects.new('hinge', None); link(piv); piv.location = (-.004, -.014, 0); piv.rotation_euler = (0, 0, A)
def on(o): o.parent = piv; return o
on(box('cover', (W / 2 + .016, -.008, H / 2), (W + .040, .034, H + .05), red, .010)); on(box('lining', (W / 2 + .012, .0105, H / 2), (W - .02, .003, H - .01), inner))
Y = -.0262
def path(name, pts, r, flat=.42, cyc=True): t = tube(name, [(x, 0, z) for x, z in pts], r, au, cyc, 4); t.location = (0, Y, 0); t.scale = (1, flat, 1); return on(t)
cx = W / 2 + .018; aw = W / 2 - .060
arch = arch_points(aw, H * .545, H * .345, 22, cx); path('arch', [(cx - aw, .070)] + arch + [(cx + aw, .070)], .0125)
aw2 = aw - .034; arch2 = arch_points(aw2, H * .545, H * .300, 22, cx); path('arch2', [(cx - aw2, .104)] + arch2 + [(cx + aw2, .104)], .0050)
def bez(segs, n=14):
    out = [segs[0][0]]
    for g in segs:
        for j in range(1, n + 1): t = j / n; out.append(tuple((1 - t) ** 3 * a + 3 * t * (1 - t) ** 2 * b + 3 * t * t * (1 - t) * c + t ** 3 * d for a, b, c, d in zip(*g)))
    return out[:-1]
# the flame: one tongue with a hook of wind in it, and a smaller one cut out of its heart
OUT = bez([((.06, 1.00), (.10, .78), (.44, .66), (.44, .34)), ((.44, .34), (.44, .10), (.24, .00), (.00, .00)), ((.00, .00), (-.26, .00), (-.44, .12), (-.44, .36)), ((-.44, .36), (-.44, .52), (-.32, .60), (-.27, .74)), ((-.27, .74), (-.18, .68), (-.13, .60), (-.12, .52)), ((-.12, .52), (.02, .64), (.10, .82), (.06, 1.00))])
INN = bez([((.03, .50), (.05, .40), (.20, .34), (.20, .20)), ((.20, .20), (.20, .09), (.11, .055), (.00, .055)), ((.00, .055), (-.12, .055), (-.20, .10), (-.20, .21)), ((-.20, .21), (-.20, .32), (-.02, .36), (.03, .50))])
k = .375; fx = cx; fz = .245
cu = bpy.data.curves.new('flame', 'CURVE'); cu.dimensions = '2D'; cu.fill_mode = 'BOTH'; cu.extrude = .0035; cu.bevel_depth = .0060; cu.bevel_resolution = 3
for pts in (OUT, INN):
    q = cu.splines.new('POLY'); q.points.add(len(pts) - 1); q.use_cyclic_u = True
    for p, (x, z) in zip(q.points, pts): p.co = (x * k, z * k, 0, 1)
fl = bpy.data.objects.new('flame', cu); link(fl); cu.materials.append(au); fl.rotation_euler = (math.pi / 2, 0, 0); fl.location = (fx, Y, fz); on(fl)

# something for the gold to mirror: a dark room with a bright band
w = bpy.context.scene.world; t = w.node_tree; bg = t.nodes.get('Background'); c = t.nodes.new('ShaderNodeTexCoord'); sp = t.nodes.new('ShaderNodeSeparateXYZ'); mr = t.nodes.new('ShaderNodeMapRange'); r = t.nodes.new('ShaderNodeValToRGB'); mr.inputs[1].default_value = -1; mr.inputs[2].default_value = 1
e = r.color_ramp.elements; e[0].position = 0; e[0].color = (.02, .015, .012, 1); e[1].position = 1; e[1].color = (.55, .52, .56, 1)
for p, q in ((.44, (.05, .035, .03, 1)), (.55, (.85, .55, .30, 1)), (.63, (.12, .11, .15, 1)), (.80, (.22, .26, .36, 1))): x = e.new(p); x.color = q
t.links.new(c.outputs['Generated'], sp.inputs[0]); t.links.new(sp.outputs[2], mr.inputs[0]); t.links.new(mr.outputs[0], r.inputs[0]); t.links.new(r.outputs[0], bg.inputs[0]); bg.inputs[1].default_value = .75

tx = W * .50
aim(light('AREA', (-1.3, -2.1, 2.0), '#ffdcb4', 66, 1.0), (.2, 0, .45)); aim(light('AREA', (.6, -2.6, .1), '#9fb4e6', 9, 1.6), (.3, 0, .4)); aim(light('AREA', (-1.0, 1.2, 1.5), '#7f9be0', 40, .8), (0, 0, .5))
aim(light('AREA', (-2.7, .42, .22), '#ffe6c0', 24, 1.9), (.2, -.2, .45))   # (what the flat gold mirrors)
aim(light('AREA', (1.5, -1.2, .5), '#ffb455', 7, .7), (.5, .1, .45))   # (the light it gives falls back on its own edges)
camera((tx + 1.02, -3.9, .76), (tx + .004, -.16, H / 2 - .010), 77, 1080, 1080)
s.cycles.sample_clamp_indirect = 8; s.render.threads = os.cpu_count() or 2
import json
def hp(x, z, y=-.025): ca, sa = math.cos(A), math.sin(A); return spot((piv.location.x + x * ca - y * sa, piv.location.y + x * sa + y * ca, z))[:2]
json.dump(dict(cover=[hp(-.004, -.025), hp(W + .036, -.025), hp(W + .036, H + .025), hp(-.004, H + .025)], flame=[hp(fx + x * k, fz + z * k) for x, z in OUT], heart=[hp(fx + x * k, fz + z * k) for x, z in INN],
    page=[spot(q)[:2] for q in ((0, 0, .025), (W - .032, 0, .025), (W - .032, 0, H - .025), (0, 0, H - .025))], back=[spot(q)[:2] for q in ((0, D, -.025), (W + .029, D, -.025), (W + .029, D, H + .025), (0, D, H + .025))]), open('out/ICON.json', 'w'))
print('углы', spot((-.03, 0, 0)), spot((W, D, H)), 'край крышки', spot((piv.location.x + (W + .036) * math.cos(A), (W + .036) * math.sin(A), 0)))
s.cycles.samples = sm; s.render.resolution_percentage = int(sc * 100); s.render.image_settings.file_format = 'OPEN_EXR'; s.render.image_settings.color_depth = '16'; s.render.image_settings.color_mode = 'RGBA'; s.render.filepath = os.path.abspath('out/ICON.exr') if sc >= 1 else os.path.abspath('out/ICONt.exr')
tt = time.time(); bpy.ops.render.render(write_still=True); print('%.0f с' % (time.time() - tt))
