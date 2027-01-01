import sys; sys.path.insert(0, __import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from kit import *
import tower
# места ламп башни на картинке
R=5.0; LV=2.75; N=14; a0,a1=math.radians(-24),math.radians(204)
reset(); camera((0, -5.6, 1.35), (0, 3.0, 3.15), 19.5, 1080, 760)
out=[]
for lv in range(4):
    for b in range(1,N,2):
        a=a0+(a1-a0)*b/N; x,y,z=(R-.46)*math.cos(a),(R-.46)*math.sin(a),lv*LV+1.75; p=spot((x,y,z+.03))
        if -.02<p[0]<1.02 and -.02<p[1]<1.0 and p[2]>0: out.append((p[0],p[1],round(6/p[2],2)))
print('ЛАМПЫ', out)
print('глобус', spot((0,0,1.16)), spot((0,0,0)), 'верх', spot((0,0,9)))
