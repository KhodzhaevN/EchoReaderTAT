"""A cloth-bound book seen from the front: what light does to it — for any colour and any gold the app lays on."""
import sys; sys.path.insert(0, __import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from kit import *
def scene(w=600, h=900, cloth='#9a9a9a', foil=None, title=None):
    s = reset(); BW, BH, T = 1.0, 1.5, 0.16
    mm = M('cloth'); o = mm.obj()
    # linen: two families of threads that cross
    def threads(ax, k, seed):
        mp = mm.n('ShaderNodeMapping'); sc = [1, 1, 1]; sc[ax] = 0.10; mp.inputs['Scale'].default_value = tuple(sc); mp.inputs['Location'].default_value = (seed, seed * 2, 0); mm.l(o, mp.inputs['Vector'])
        n = mm.n('ShaderNodeTexNoise'); n.inputs['Scale'].default_value = k; n.inputs['Detail'].default_value = 2; mm.l(mp.outputs[0], n.inputs['Vector']); return n.outputs[0]
    a, b = threads(0, 210, 1.3), threads(2, 210, 4.1)
    mx = mm.n('ShaderNodeMath', operation='MAXIMUM'); mm.l(a, mx.inputs[0]); mm.l(b, mx.inputs[1])
    big = mm.n('ShaderNodeTexNoise'); big.inputs['Scale'].default_value = 3.0; big.inputs['Detail'].default_value = 6; mm.l(o, big.inputs['Vector'])
    c = hexc(cloth); base = mm.n('ShaderNodeMix', data_type='RGBA', blend_type='MULTIPLY'); base.inputs[0].default_value = 1.0
    mm.l(ramp(mm, mx.outputs[0], [(0.42, tuple(x * 0.62 for x in c)), (0.66, c)]), base.inputs[6]); mm.l(ramp(mm, big.outputs[0], [(0.3, (0.86, 0.86, 0.86)), (0.7, (1, 1, 1))]), base.inputs[7]); mm.l(base.outputs[2], mm.b.inputs['Base Color'])
    mm.set(rough=0.78, sheen=0.35, spec=0.3); mm.l(bump(mm, mx.outputs[0], 0.55, 0.006), mm.b.inputs['Normal']); cl = mm.m
    # the board: a slab with a round spine on the left and the groove of the hinge
    n = 72; prof = []
    for i in range(n + 1):
        u = i / n; x = u * BW; z = 0.0
        if u < 0.055: q = u / 0.055; z = -0.060 * (1 - math.sin(q * math.pi / 2)) + 0.004
        elif u < 0.115: q = (u - 0.055) / 0.06; z = 0.004 - 0.022 * math.sin(q * math.pi) ** 1.3
        elif u > 0.985: q = (u - 0.985) / 0.015; z = 0.004 - 0.012 * (1 - math.sqrt(max(0, 1 - q * q)))
        else: z = 0.004
        prof.append((x - BW / 2, -z))
    me = bpy.data.meshes.new('board'); vs = []; fs = []; rows = 60
    for j in range(rows + 1):
        v = j / rows; y = v * BH - BH / 2; e = min(v, 1 - v) * BH; d = 0.012 * (1 - math.sqrt(max(0, 1 - max(0, 1 - e / 0.016) ** 2))) if e < 0.016 else 0
        for x, z in prof: vs.append((x, z + d, y))
    k = n + 1
    for j in range(rows):
        for i in range(n): fs.append((j * k + i, j * k + i + 1, (j + 1) * k + i + 1, (j + 1) * k + i))
    me.from_pydata(vs, [], fs); me.update(); bd = bpy.data.objects.new('board', me); link(bd); me.materials.append(cl)
    for p in me.polygons: p.use_smooth = True
    # light from the upper left, a warm one from the right, a soft sky
    a = light('AREA', (-1.5, -2.2, 1.9), (1.0, 0.96, 0.90), 78, 0.9, group='l'); aim(a, (0, 0, 0.1))
    a = light('AREA', (1.9, -2.4, -0.6), (1.0, 0.93, 0.85), 16, 1.6, group='l'); aim(a, (0, 0, 0))
    c = camera((0, -6, 0), (0, 0, 0), 50, w, h); c.data.type = 'ORTHO'; c.data.ortho_scale = BW * 1.0; c.data.sensor_fit = 'HORIZONTAL'
    return s
if __name__ == '__main__':
    scene(); render('out/cover.exr', ['l'], int(sys.argv[1]), float(sys.argv[2]), ((1, 1, 1), 0.16))
