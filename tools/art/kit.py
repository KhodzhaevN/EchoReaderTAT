"""The workshop: small helpers to build the library's rooms in Blender and to render them pass by pass."""
import bpy, bmesh, math, random, os, sys, time
from mathutils import Vector, Matrix, Euler

def reset():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    s = bpy.context.scene
    s.render.engine = 'CYCLES'; s.cycles.device = 'CPU'
    s.render.threads_mode = 'FIXED'; s.render.threads = 2
    s.cycles.use_denoising = True
    try: s.cycles.denoiser = 'OPENIMAGEDENOISE'; s.cycles.denoising_input_passes = 'RGB_ALBEDO_NORMAL'
    except Exception as e: print('denoiser', e)
    s.cycles.use_adaptive_sampling = True; s.cycles.adaptive_threshold = 0.03
    s.cycles.max_bounces = 7; s.cycles.diffuse_bounces = 4; s.cycles.glossy_bounces = 3; s.cycles.transmission_bounces = 4
    s.cycles.caustics_reflective = False; s.cycles.caustics_refractive = False
    s.cycles.sample_clamp_indirect = 4.0
    s.view_settings.view_transform = 'Raw' if 'Raw' in [x.name for x in bpy.types.ColorManagedViewSettings.bl_rna.properties['view_transform'].enum_items] else 'Standard'
    s.render.film_transparent = True
    w = bpy.data.worlds.new('w'); s.world = w; w.use_nodes = True
    return s

def world(color, strength):
    bg = bpy.context.scene.world.node_tree.nodes.get('Background')
    bg.inputs[0].default_value = (*color, 1); bg.inputs[1].default_value = strength

def hexc(h):
    """sRGB hex to linear."""
    h = h.lstrip('#'); c = [int(h[i:i+2], 16) / 255 for i in (0, 2, 4)]
    return tuple(((x + 0.055) / 1.055) ** 2.4 if x > 0.04045 else x / 12.92 for x in c)

def link(o, col=None):
    (col or bpy.context.scene.collection).objects.link(o); return o

# ---------------------------------------------------------------- materials
class M:
    """A Principled material with a few procedural touches."""
    def __init__(self, name):
        self.m = bpy.data.materials.new(name); self.m.use_nodes = True
        self.t = self.m.node_tree; self.b = self.t.nodes.get('Principled BSDF'); self.coord = None
    def n(self, kind, **kw):
        x = self.t.nodes.new(kind)
        for k, v in kw.items():
            if k.startswith('i_'): x.inputs[k[2:].replace('_', ' ')].default_value = v
            else: setattr(x, k, v)
        return x
    def l(self, a, b): self.t.links.new(a, b)
    def set(self, **kw):
        names = dict(base='Base Color', rough='Roughness', metal='Metallic', spec='Specular IOR Level', coat='Coat Weight', sheen='Sheen Weight', emit='Emission Color', power='Emission Strength', trans='Transmission Weight', ior='IOR', alpha='Alpha', sss='Subsurface Weight')
        for k, v in kw.items():
            i = self.b.inputs.get(names[k])
            if i is None: print('нет входа', k); continue
            i.default_value = (*v, 1) if isinstance(v, tuple) and len(v) == 3 else v
        return self
    def obj(self):
        if self.coord is None: self.coord = self.n('ShaderNodeTexCoord')
        return self.coord.outputs['Object']

def plain(name, color, rough=0.6, metal=0.0, **kw):
    return M(name).set(base=hexc(color) if isinstance(color, str) else color, rough=rough, metal=metal, **kw).m

def glow(name, color, power):
    return M(name).set(base=(0, 0, 0), emit=hexc(color) if isinstance(color, str) else color, power=power).m

def ramp(mm, fac, stops):
    r = mm.n('ShaderNodeValToRGB'); e = r.color_ramp.elements
    while len(e) > 2: e.remove(e[-1])
    for i, (p, c) in enumerate(stops):
        x = e[i] if i < 2 else e.new(p)
        x.position = p; x.color = (*(hexc(c) if isinstance(c, str) else c), 1)
    mm.l(fac, r.inputs[0]); return r.outputs[0]

def bump(mm, height, strength=0.4, dist=0.03, normal=None):
    b = mm.n('ShaderNodeBump'); b.inputs['Strength'].default_value = strength; b.inputs['Distance'].default_value = dist
    mm.l(height, b.inputs['Height'])
    if normal is not None: mm.l(normal, b.inputs['Normal'])
    return b.outputs[0]

def stone(name='stone', a='#6f675d', b='#4b453e', scale=1.0, blocks=True, block=(0.95, 0.42), rough=0.82, mortar='#2e2a26', deep=0.5, flat=False):
    """Cut stone: blocks with worn faces, darker in the joints."""
    mm = M(name); o = mm.obj()
    n1 = mm.n('ShaderNodeTexNoise'); n1.inputs['Scale'].default_value = 2.2 * scale; n1.inputs['Detail'].default_value = 8; n1.inputs['Roughness'].default_value = 0.62; mm.l(o, n1.inputs['Vector'])
    n2 = mm.n('ShaderNodeTexNoise'); n2.inputs['Scale'].default_value = 26 * scale; n2.inputs['Detail'].default_value = 5; mm.l(o, n2.inputs['Vector'])
    col = ramp(mm, n1.outputs[0], [(0.28, b), (0.72, a)])
    h = n2.outputs[0]
    if blocks:
        # (bricks are laid in the plane the object's own coordinates give: x along, z up)
        sep = mm.n('ShaderNodeSeparateXYZ'); mm.l(o, sep.inputs[0]); add = mm.n('ShaderNodeMath', operation='ADD'); mm.l(sep.outputs[0], add.inputs[0]); mm.l(sep.outputs[1], add.inputs[1])
        cmb = mm.n('ShaderNodeCombineXYZ'); mm.l(sep.outputs[0] if flat else add.outputs[0], cmb.inputs[0]); mm.l(sep.outputs[1] if flat else sep.outputs[2], cmb.inputs[1])
        wob = mm.n('ShaderNodeTexNoise'); wob.inputs['Scale'].default_value = 1.7; mm.l(o, wob.inputs['Vector'])
        mixv = mm.n('ShaderNodeVectorMath', operation='MULTIPLY_ADD'); mm.l(wob.outputs[1], mixv.inputs[0]); mixv.inputs[1].default_value = (0.05, 0.05, 0); mm.l(cmb.outputs[0], mixv.inputs[2])
        br = mm.n('ShaderNodeTexBrick'); br.inputs['Scale'].default_value = 1.0; br.inputs['Brick Width'].default_value = block[0]; br.inputs['Row Height'].default_value = block[1]
        br.inputs['Mortar Size'].default_value = 0.012; br.inputs['Mortar Smooth'].default_value = 0.35; br.inputs['Bias'].default_value = 0.0
        br.inputs['Color1'].default_value = (1, 1, 1, 1); br.inputs['Color2'].default_value = (0.62, 0.62, 0.62, 1); br.inputs['Mortar'].default_value = (0.18, 0.18, 0.18, 1)
        mm.l(mixv.outputs[0], br.inputs['Vector'])
        mul = mm.n('ShaderNodeMix', data_type='RGBA', blend_type='MULTIPLY'); mul.inputs[0].default_value = 0.75
        mm.l(col, mul.inputs[6]); mm.l(br.outputs[0], mul.inputs[7]); col = mul.outputs[2]
        inv = mm.n('ShaderNodeMath', operation='SUBTRACT'); inv.inputs[0].default_value = 1.0; mm.l(br.outputs['Fac'], inv.inputs[1])
        mx = mm.n('ShaderNodeMath', operation='MULTIPLY_ADD'); mm.l(n2.outputs[0], mx.inputs[0]); mx.inputs[1].default_value = 0.28; mm.l(inv.outputs[0], mx.inputs[2]); h = mx.outputs[0]
    mm.l(col, mm.b.inputs['Base Color']); mm.b.inputs['Roughness'].default_value = rough
    mm.l(bump(mm, h, deep, 0.05), mm.b.inputs['Normal'])
    return mm.m

def wood(name='wood', dark='#2c1a0f', light='#6b4324', scale=1.0, rough=0.45, axis='Z', coat=0.15, ring=7.0):
    mm = M(name); o = mm.obj()
    mp = mm.n('ShaderNodeMapping'); s = {'X': (0.12, 1, 1), 'Y': (1, 0.12, 1), 'Z': (1, 1, 0.12)}[axis]; mp.inputs['Scale'].default_value = tuple(x * scale for x in s); mm.l(o, mp.inputs['Vector'])
    n = mm.n('ShaderNodeTexNoise'); n.inputs['Scale'].default_value = ring; n.inputs['Detail'].default_value = 9; n.inputs['Roughness'].default_value = 0.66; n.inputs['Distortion'].default_value = 0.9; mm.l(mp.outputs[0], n.inputs['Vector'])
    f = mm.n('ShaderNodeTexNoise'); f.inputs['Scale'].default_value = ring * 9; f.inputs['Detail'].default_value = 3; mm.l(mp.outputs[0], f.inputs['Vector'])
    mx = mm.n('ShaderNodeMath', operation='MULTIPLY_ADD'); mm.l(f.outputs[0], mx.inputs[0]); mx.inputs[1].default_value = 0.35; mm.l(n.outputs[0], mx.inputs[2])
    mm.l(ramp(mm, mx.outputs[0], [(0.42, dark), (0.9, light)]), mm.b.inputs['Base Color'])
    mm.b.inputs['Roughness'].default_value = rough; mm.b.inputs['Coat Weight'].default_value = coat
    mm.l(bump(mm, mx.outputs[0], 0.25, 0.01), mm.b.inputs['Normal'])
    return mm.m

def iron(name='iron', color='#2a2725', rough=0.42):
    mm = M(name); o = mm.obj(); n = mm.n('ShaderNodeTexNoise'); n.inputs['Scale'].default_value = 18; n.inputs['Detail'].default_value = 6; mm.l(o, n.inputs['Vector'])
    mm.set(base=hexc(color), metal=0.9, rough=rough); mm.l(bump(mm, n.outputs[0], 0.35, 0.008), mm.b.inputs['Normal']); return mm.m

def gold(name='gold', color='#d9a441', rough=0.28):
    return M(name).set(base=hexc(color), metal=1.0, rough=rough).m

# ---------------------------------------------------------------- shapes
def box(name, loc, size, mat=None, bevel=0.0, rot=(0, 0, 0), seg=2, col=None):
    me = bpy.data.meshes.new(name); bm = bmesh.new(); bmesh.ops.create_cube(bm, size=1.0)
    bmesh.ops.scale(bm, vec=size, verts=bm.verts); bm.to_mesh(me); bm.free()
    o = bpy.data.objects.new(name, me); o.location = loc; o.rotation_euler = rot; link(o, col)
    if bevel > 0: m = o.modifiers.new('b', 'BEVEL'); m.width = bevel; m.segments = seg; m.limit_method = 'NONE'
    for p in me.polygons: p.use_smooth = bevel > 0
    if mat: me.materials.append(mat)
    return o

def lathe(name, profile, mat=None, steps=40, loc=(0, 0, 0), rot=(0, 0, 0), scale=(1, 1, 1), smooth=True):
    """A turned thing: [profile] is (radius, height) from the bottom up."""
    me = bpy.data.meshes.new(name); vs = []; fs = []; n = len(profile)
    for i in range(steps):
        a = 2 * math.pi * i / steps
        for r, z in profile: vs.append((r * math.cos(a), r * math.sin(a), z))
    for i in range(steps):
        j = (i + 1) % steps
        for k in range(n - 1): fs.append((i * n + k, j * n + k, j * n + k + 1, i * n + k + 1))
    me.from_pydata(vs, [], fs); me.validate(); me.update()
    o = bpy.data.objects.new(name, me); o.location = loc; o.rotation_euler = rot; o.scale = scale; link(o)
    for p in me.polygons: p.use_smooth = smooth
    if mat: me.materials.append(mat)
    return o

def arch_points(w, hs, h, n=18, x0=0.0):
    """Half width [w], springing [hs], rise [h]: a pointed arch from the left foot over the top to the right foot."""
    if h <= w * 1.0001:
        pts = [(-w * math.cos(math.pi * i / (2 * n)) , hs + h * math.sin(math.pi * i / (2 * n))) for i in range(2 * n + 1)]
        return [(x0 + x, z) for x, z in pts]
    c = (h * h - w * w) / (2 * w); R = w + c; top = math.acos(c / R)
    left = [(c - R * math.cos(top * i / n), hs + R * math.sin(top * i / n)) for i in range(n + 1)]
    return [(x0 + x, z) for x, z in left] + [(x0 - x, z) for x, z in reversed(left[:-1])]

def wall_with_arch(name, width, height, arch, depth, mat, y, bevel=0.03, foot=None, z0=0.0):
    """A wall in the XZ plane with an arched hole; [foot] — where the hole begins (None: from the floor)."""
    cu = bpy.data.curves.new(name, 'CURVE'); cu.dimensions = '2D'; cu.fill_mode = 'BOTH'; cu.extrude = depth / 2; cu.bevel_depth = bevel; cu.bevel_resolution = 2
    def spl(pts):
        s = cu.splines.new('POLY'); s.points.add(len(pts) - 1)
        for p, (x, z) in zip(s.points, pts): p.co = (x, z, 0, 1)
        s.use_cyclic_u = True
    spl([(-width / 2, z0), (width / 2, z0), (width / 2, height), (-width / 2, height)])
    f = arch[0][1] if foot is None else foot
    spl([(arch[0][0], f)] + arch + [(arch[-1][0], f)])
    o = bpy.data.objects.new(name, cu); o.rotation_euler = (math.pi / 2, 0, 0); o.location = (0, y, 0); link(o)
    if mat: cu.materials.append(mat)
    return o

def tube(name, pts, r, mat=None, cyclic=False, res=3, taper=None):
    cu = bpy.data.curves.new(name, 'CURVE'); cu.dimensions = '3D'; cu.bevel_depth = r; cu.bevel_resolution = res; cu.use_fill_caps = True
    s = cu.splines.new('POLY'); s.points.add(len(pts) - 1)
    for i, (p, q) in enumerate(zip(s.points, pts)): p.co = (*q, 1); p.radius = taper[i] if taper else 1.0
    s.use_cyclic_u = cyclic
    o = bpy.data.objects.new(name, cu); link(o)
    if mat: cu.materials.append(mat)
    return o

def sweep_vault(name, w, hs, h, y0, y1, mat, n=20):
    pts = arch_points(w, hs, h, n); me = bpy.data.meshes.new(name); vs = []; fs = []; k = len(pts); steps = 14
    for j in range(steps + 1):
        y = y0 + (y1 - y0) * j / steps
        for x, z in pts: vs.append((x, y, z))
    for j in range(steps):
        for i in range(k - 1): fs.append((j * k + i, j * k + i + 1, (j + 1) * k + i + 1, (j + 1) * k + i))
    me.from_pydata(vs, [], fs); me.update(); o = bpy.data.objects.new(name, me); link(o)
    for p in me.polygons: p.use_smooth = True
    me.materials.append(mat); return o

def rib(name, w, hs, h, y, r, mat, n=20, foot=0.0):
    a = arch_points(w, hs, h, n); return tube(name, [(a[0][0], y, foot)] + [(x, y, z) for x, z in a] + [(a[-1][0], y, foot)], r, mat, res=4)

# ---------------------------------------------------------------- books
SPINES = ['#5b1f1c', '#7a2e22', '#3c2415', '#21344a', '#1d3b35', '#4b3a1b', '#6a5a3a', '#2b2b33', '#4a2340', '#7b5a2c', '#8a7350', '#23414f', '#5a3a25', '#37291f', '#8c3f2b', '#2f4a2c']
class Books:
    """Rows of books: one shared box mesh per colour, each book its own object."""
    def __init__(self, seed=1, gilt=True):
        self.r = random.Random(seed); self.mats = []; self.gilt = gold('gilt', '#c79a4a', 0.35)
        for i, c in enumerate(SPINES):
            mm = M('spine%d' % i); o = mm.obj(); n = mm.n('ShaderNodeTexNoise'); n.inputs['Scale'].default_value = 30; mm.l(o, n.inputs['Vector'])
            a = hexc(c); mm.l(ramp(mm, n.outputs[0], [(0.3, tuple(x * 0.55 for x in a)), (0.75, a)]), mm.b.inputs['Base Color']); mm.b.inputs['Roughness'].default_value = 0.55
            mm.l(bump(mm, n.outputs[0], 0.2, 0.004), mm.b.inputs['Normal']); self.mats.append(mm.m)
        self.paper = plain('pages', '#cdbb93', 0.9)
        self.k = 0
    def book(self, x, y, z, w, d, h, out, lean=0.0, lie=False):
        """Stands with its spine toward [out] (+1/-1 along X) — its width goes along Y."""
        r = self.r; m = r.choice(self.mats); self.k += 1
        o = box('bk%d' % self.k, (x, y, z + h / 2), (d, w, h), m, bevel=min(w, 0.03) * 0.28, rot=(lean, 0, 0), seg=2)
        if self.gilt and r.random() < 0.55 and w > 0.035:
            for f in ([0.16, 0.84] if r.random() < 0.6 else [0.14, 0.2, 0.72]):
                box('g%d' % self.k, (x + out * d / 2 * 1.005, y, z + h * f), (0.004, w * 0.86, 0.008), self.gilt)
        return o
    def row(self, x, y0, y1, z, hmax, depth, out, full=0.94):
        """Books along Y from y0 to y1 on a board at height z."""
        r = self.r; y = y0
        while y < y1 - 0.02:
            if r.random() > full: y += r.uniform(0.05, 0.28); continue
            g = r.random()
            if g < 0.06 and y1 - y > 0.34:
                # a lying pile
                zz = z
                for _ in range(r.randint(2, 4)):
                    t = r.uniform(0.03, 0.06); L = r.uniform(0.24, 0.31); self.k += 1
                    box('bl%d' % self.k, (x + r.uniform(-0.01, 0.01), y + L / 2, zz + t / 2), (depth * r.uniform(0.85, 1), L, t), r.choice(self.mats), bevel=0.008, rot=(0, 0, r.uniform(-0.08, 0.08))); zz += t
                y += 0.34; continue
            base = r.uniform(0.55, 0.96) * hmax
            for _ in range(r.randint(3, 9)):
                w = r.uniform(0.022, 0.062); h = base * r.uniform(0.9, 1.0) if r.random() < 0.6 else hmax * r.uniform(0.55, 0.97); d = depth * r.uniform(0.8, 1.0)
                if y + w > y1: return
                self.book(x + out * (d - depth) / 2, y + w / 2, z, w, d, min(h, hmax * 0.97), out); y += w + 0.0015
            if r.random() < 0.3 and y + 0.09 < y1:
                w = 0.04; h = hmax * 0.8; self.book(x, y + 0.055, z - 0.004, w, depth * 0.9, h, out, lean=0.13); y += 0.12

def shelf(books, x, y0, y1, z0, z1, depth, out, mat, rows, side=0.045, back=None):
    """A bookcase along the side wall: [x] its back, opens toward [out]."""
    cx = x + out * depth / 2; h = (z1 - z0) / rows
    for y in (y0, y1): box('up', (cx, y, (z0 + z1) / 2), (depth, side, z1 - z0), mat, 0.008)
    box('bk', (x + out * 0.01, (y0 + y1) / 2, (z0 + z1) / 2), (0.02, y1 - y0, z1 - z0), back or mat)
    for i in range(rows + 1): box('bd', (cx, (y0 + y1) / 2, z0 + h * i), (depth * 1.02, y1 - y0 + side, 0.035), mat, 0.008)
    for i in range(rows): books.row(x + out * (depth * 0.52), y0 + side, y1 - side, z0 + h * i + 0.018, h - 0.05, depth * 0.78, out)
    box('cor', (cx + out * 0.02, (y0 + y1) / 2, z1 + 0.05), (depth + 0.08, y1 - y0 + side * 2, 0.09), mat, 0.02)

def open_book(name, loc, size, rot, page, cover, lines=None):
    """An open book lying on [loc]: two swelling page blocks over its covers; [size] — one page's width, height."""
    w, h = size; root = bpy.data.objects.new(name, None); link(root); root.location = loc; root.rotation_euler = rot
    n = 22
    for s in (-1, 1):
        me = bpy.data.meshes.new(name + 'p'); vs = []; fs = []; t = 0.055 * w / 0.3
        prof = []
        for i in range(n + 1):
            u = i / n; z = t * (0.35 + 1.15 * math.sin(math.pi * min(1, u * 1.02) ** 0.62) * (1 - 0.38 * u)) * (1 if u > 0 else 1)
            z = t * (1.35 * (1 - math.exp(-u * 11)) * (1 - 0.42 * u * u) + 0.12); prof.append((s * u * w, z))
        for y in (-h / 2, h / 2):
            for x, z in prof: vs.append((x, y, z))
            for x, z in prof: vs.append((x, y, 0.008))
        k = n + 1
        for i in range(n):
            fs += [(i, i + 1, 2 * k + i + 1, 2 * k + i), (k + i, k + i + 1, i + 1, i), (2 * k + i, 2 * k + i + 1, 3 * k + i + 1, 3 * k + i)]
        fs.append((n, k + n, 3 * k + n, 2 * k + n))
        me.from_pydata(vs, [], fs); me.update(); me.validate()
        uv = me.uv_layers.new(name='uv')
        for p in me.polygons:
            for li in p.loop_indices:
                v = me.vertices[me.loops[li].vertex_index].co; uv.data[li].uv = (abs(v.x) / w, v.y / h + 0.5)
        o = bpy.data.objects.new(name + 'p', me); o.parent = root; link(o); me.materials.append(page)
        bmm = bmesh.new(); bmm.from_mesh(me); bmesh.ops.recalc_face_normals(bmm, faces=bmm.faces); bmm.to_mesh(me); bmm.free()
        for p in me.polygons: p.use_smooth = True
        c = box(name + 'c', (s * w * 0.515, 0, 0.0), (w * 1.05, h * 1.05, 0.016), cover, 0.006); c.parent = root
    return root

def page_mat(name='page', ink='#3a2f25', paper='#efe3c6', rows=22, lines=True):
    """A printed page: soft lines of text, a margin."""
    mm = M(name); uv = mm.n('ShaderNodeUVMap'); sep = mm.n('ShaderNodeSeparateXYZ'); mm.l(uv.outputs[0], sep.inputs[0])
    if not lines: return mm.set(base=hexc(paper), rough=0.8).m
    def math_(op, a, b=None, c=None):
        x = mm.n('ShaderNodeMath', operation=op)
        for i, v in enumerate((a, b, c)):
            if v is None: continue
            if isinstance(v, (int, float)): x.inputs[i].default_value = v
            else: mm.l(v, x.inputs[i])
        return x.outputs[0]
    u, v = sep.outputs[0], sep.outputs[1]
    row = math_('MULTIPLY', v, rows); fr = math_('FRACT', row); line = math_('MULTIPLY', math_('GREATER_THAN', fr, 0.34), math_('LESS_THAN', fr, 0.66))
    fl = math_('FLOOR', row); cmb = mm.n('ShaderNodeCombineXYZ'); mm.l(math_('MULTIPLY', u, 15.0), cmb.inputs[0]); mm.l(math_('MULTIPLY', fl, 7.31), cmb.inputs[1])
    nz = mm.n('ShaderNodeTexNoise'); nz.inputs['Scale'].default_value = 1.6; nz.inputs['Detail'].default_value = 1; mm.l(cmb.outputs[0], nz.inputs['Vector'])
    word = math_('LESS_THAN', nz.outputs[0], 0.60)
    mar = math_('MULTIPLY', math_('MULTIPLY', math_('GREATER_THAN', u, 0.13), math_('LESS_THAN', u, 0.86)), math_('MULTIPLY', math_('GREATER_THAN', v, 0.10), math_('LESS_THAN', v, 0.90)))
    fac = math_('MULTIPLY', math_('MULTIPLY', line, word), mar)
    mix = mm.n('ShaderNodeMix', data_type='RGBA'); mix.inputs[6].default_value = (*hexc(paper), 1); mix.inputs[7].default_value = (*tuple(a * 0.55 + b * 0.45 for a, b in zip(hexc(ink), hexc(paper))), 1)
    mm.l(fac, mix.inputs[0]); mm.l(mix.outputs[2], mm.b.inputs['Base Color']); mm.b.inputs['Roughness'].default_value = 0.85; return mm.m

def window_wall(y, width, height, win, mat, rb, lead, glass_z0, bars=(), rows=5, thick=0.5, frame=0.07):
    """A wall with an arched window in it: stone frame, sill, bars of stone, thin leads; behind it is nothing — the app's own sky."""
    wall_with_arch('back', width, height, win, thick, mat, y, 0.03, foot=glass_z0); x0 = win[0][0]; x1 = win[-1][0]; hs = win[0][1]
    def edge(x):
        for (a, z), (b, zz) in zip(win, win[1:]):
            if min(a, b) <= x <= max(a, b): return z + (zz - z) * (x - a) / (b - a + 1e-9)
        return hs
    def half(z):
        if z <= hs: return (x1 - x0) / 2
        for (a, z0), (b, z1) in zip(win, win[1:]):
            if z0 <= z <= z1: return abs((a + (b - a) * (z - z0) / (z1 - z0 + 1e-9)) - (x0 + x1) / 2)
        return 0
    tube('frame', [(x0 - frame * .4, y - thick / 2, glass_z0)] + [(x + (x - (x0 + x1) / 2) * 0.03, y - thick / 2, z + 0.02) for x, z in win] + [(x1 + frame * .4, y - thick / 2, glass_z0)], frame, rb, res=4)
    box('sill', ((x0 + x1) / 2, y - thick / 2 - 0.05, glass_z0 - 0.04), (x1 - x0 + 0.5, 0.34, 0.08), rb, 0.02)
    for x in bars: tube('bar', [(x, y, glass_z0), (x, y, edge(x))], 0.028, rb, res=3)
    top = max(z for _, z in win); cx = (x0 + x1) / 2
    for i in range(1, rows + 3):
        z = glass_z0 + (hs - glass_z0) * i / rows; h = half(z) if z < top else 0
        if h > 0.05: tube('ld', [(cx - h, y, z), (cx + h, y, z)], 0.008, lead)
    xs = sorted([x0] + list(bars) + [x1])
    for a, b in zip(xs, xs[1:]): tube('ld', [((a + b) / 2, y, glass_z0), ((a + b) / 2, y, edge((a + b) / 2))], 0.007, lead)

class Heap:
    """Thousands of boxes as one mesh: each with its place, size, turn and material."""
    V = [(-.5, -.5, -.5), (.5, -.5, -.5), (.5, .5, -.5), (-.5, .5, -.5), (-.5, -.5, .5), (.5, -.5, .5), (.5, .5, .5), (-.5, .5, .5)]
    F = [(0, 3, 2, 1), (4, 5, 6, 7), (0, 1, 5, 4), (1, 2, 6, 5), (2, 3, 7, 6), (3, 0, 4, 7)]
    def __init__(self): self.v = []; self.f = []; self.m = []; self.mats = []
    def add(self, loc, size, mat, rot=(0, 0, 0)):
        if mat not in self.mats: self.mats.append(mat)
        i = len(self.v); R = Euler(rot).to_matrix(); L = Vector(loc)
        for x, y, z in self.V: self.v.append(tuple(R @ Vector((x * size[0], y * size[1], z * size[2])) + L))
        for f in self.F: self.f.append(tuple(i + k for k in f)); self.m.append(self.mats.index(mat))
    def done(self, name, bevel=0.0):
        me = bpy.data.meshes.new(name); me.from_pydata(self.v, [], self.f)
        for m in self.mats: me.materials.append(m)
        me.polygons.foreach_set('material_index', self.m); me.update(); o = bpy.data.objects.new(name, me); link(o)
        if bevel: b = o.modifiers.new('b', 'BEVEL'); b.width = bevel; b.segments = 1
        return o

# ---------------------------------------------------------------- lights and camera
def light(kind, loc, color, energy, size=0.1, rot=(0, 0, 0), group=None, spread=None, size_y=None, angle=None):
    d = bpy.data.lights.new(group or kind, kind); d.color = color if isinstance(color, tuple) else hexc(color); d.energy = energy
    if kind == 'AREA':
        d.size = size
        if size_y: d.shape = 'RECTANGLE'; d.size_y = size_y
        if spread: d.spread = spread
    elif kind == 'SUN': d.angle = angle if angle is not None else 0.01
    else: d.shadow_soft_size = size
    o = bpy.data.objects.new(d.name, d); o.location = loc; o.rotation_euler = rot; link(o); o['group'] = group or ''; return o

def aim(o, target):
    d = Vector(target) - o.location; o.rotation_euler = d.to_track_quat('-Z', 'Y').to_euler(); return o

def camera(loc, target, lens, w, h, dof=None, fstop=2.8, shift=(0, 0)):
    c = bpy.data.cameras.new('cam'); c.lens = lens; c.sensor_width = 36; c.sensor_fit = 'HORIZONTAL'; c.shift_x, c.shift_y = shift
    if dof: c.dof.use_dof = True; c.dof.focus_distance = dof; c.dof.aperture_fstop = fstop
    o = bpy.data.objects.new('cam', c); o.location = loc; link(o); aim(o, target); s = bpy.context.scene; s.camera = o
    s.render.resolution_x = w; s.render.resolution_y = h; s.render.resolution_percentage = 100; return o

def spot(p):
    """Where a point of the room is in the picture: shares of its width and height."""
    from bpy_extras.object_utils import world_to_camera_view
    s = bpy.context.scene; bpy.context.view_layer.update(); v = world_to_camera_view(s, s.camera, Vector(p)); return (round(v.x, 4), round(1 - v.y, 4), round(v.z, 3))

def render(path, groups, samples=32, scale=1.0, ambient=None):
    """Only the lights of [groups] shine; linear float picture."""
    s = bpy.context.scene
    for o in bpy.data.objects:
        if o.get('group', None) is not None and o['group'] != '': o.hide_render = o['group'] not in groups
    for m in bpy.data.materials:
        # things that shine by themselves shine only together with their lamp
        if m.get('glow_group'):
            b = m.node_tree.nodes.get('Principled BSDF'); i = b.inputs['Emission Strength']
            if 'glow_power' not in m: m['glow_power'] = i.default_value
            i.default_value = m['glow_power'] if m['glow_group'] in groups or m['glow_group'] + 'B' in groups else 0.0
    if ambient != ((0, 0, 0), 0): world(*(ambient or ((0, 0, 0), 0.0)))
    s.cycles.samples = samples; s.render.resolution_percentage = int(scale * 100)
    s.render.image_settings.file_format = 'OPEN_EXR'; s.render.image_settings.color_depth = '16'; s.render.image_settings.color_mode = 'RGBA'; s.render.image_settings.exr_codec = 'ZIP'
    s.render.filepath = path; t = time.time(); bpy.ops.render.render(write_still=True); print('%s: %.0f с' % (os.path.basename(path), time.time() - t), flush=True)
