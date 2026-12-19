"""Replace Caraxes's flat painted teeth with small, crooked, tapered 3-cube teeth."""
import sys, json, math, random
import numpy as np
from PIL import Image
src_geo, src_png, out_geo, out_png = sys.argv[1:5]
seed = int(sys.argv[5]) if len(sys.argv) > 5 else 7
SCALE = float(sys.argv[6]) if len(sys.argv) > 6 else 1.0
rnd = random.Random(seed)
geo = json.load(open(src_geo)); g = geo['minecraft:geometry'][0]
B = {b['name']: b for b in g['bones']}
OLD_UP = {(342, 628), (348, 628), (8, 375)}
OLD_LO = {(452, 629), (460, 629)}
def nuv(c):
    u = c['uv']; return tuple(u['north']['uv']) if isinstance(u, dict) else tuple(u)
B['drogon2']['cubes'] = [c for c in B['drogon2']['cubes'] if nuv(c) not in OLD_UP]
B['jaw']['cubes'] = [c for c in B['jaw']['cubes'] if nuv(c) not in OLD_LO]
B['drogon2']['cubes'] = [c for c in B['drogon2']['cubes'] if not c.get('name', '').startswith('tooth')]
B['jaw']['cubes'] = [c for c in B['jaw']['cubes'] if not c.get('name', '').startswith('tooth')]

# ---- palette: 4 enamel variants x 3 segments, 4 px tall gradients (row 0 = tip end) ----
PU, PV = 928, 112
im = Image.open(src_png).convert('RGBA'); px = im.load()
base = {
  0: [[(212,201,176),(196,183,156),(170,153,124),(128,104,80)],
      [(228,220,200),(221,212,190),(213,203,179),(205,194,168)],
      [(247,243,233),(241,235,222),(235,228,211),(229,220,201)]],
}
def tint(pal, m, add=(0,0,0)):
    return [[tuple(max(0, min(255, int(c[i]*m[i] + add[i]))) for i in range(3)) for c in seg] for seg in pal]
var = [base[0], tint(base[0], (1.0, 0.96, 0.82)), tint(base[0], (0.9, 0.84, 0.74)), tint(base[0], (1.03, 1.03, 1.04), (4, 5, 8))]
for v, pal in enumerate(var):
    for k in range(3):
        for r in range(4):
            px[PU + v*4 + k, PV + r] = pal[k][r] + (255,)
im.save(out_png)

def unit(v):
    n = math.sqrt(sum(x*x for x in v)); return [x/n for x in v]
def rot_for(d):
    # bedrock euler (deg) whose ZYX rotation (mod space, x mirrored) maps local +Y onto d
    dm = (-d[0], d[1], d[2])
    a = math.asin(max(-1.0, min(1.0, dm[2])))
    gmm = math.atan2(-dm[0], dm[1])
    return [round(-math.degrees(a), 3), 0, round(math.degrees(gmm), 3)]
def tooth(root, down, out, fwd_axis, T, w, bend, name, variant, to_deg=None):
    """root: point; down: +1 upper (teeth point -y), -1 lower; out: outward unit (x,z)."""
    ty = -1.0 if down > 0 else 1.0
    crooked = rnd.random() < 0.2
    to = math.radians(min(42, max(-6, rnd.gauss(13, 8) + (rnd.uniform(-18, 26) if crooked else 0))))
    if to_deg is not None:
        to = math.radians(to_deg); crooked = False
    elif down < 0:
        # lower teeth stay inside the upper lip when the mouth shuts, so they lean fore and aft instead
        to = min(to, math.radians(15))
    tf = math.radians(rnd.gauss(-3, 9) + (rnd.uniform(-28, 28) if crooked else 0))
    d = [out[0]*math.sin(to), ty*math.cos(to)*math.cos(tf), out[1]*math.sin(to)]
    d = unit([d[0] + fwd_axis[0]*math.sin(tf), d[1], d[2] + fwd_axis[1]*math.sin(tf)])
    # recurve: the tip hooks back toward the throat (+z) and a little sideways at random
    hook = [rnd.uniform(-0.12, 0.12), 0.0, math.tan(math.radians(bend))]
    cubes = []; p = list(root)
    for k, (fl, fw) in enumerate(((0.42, 1.0), (0.33, 0.64), (0.25, 0.34))):
        dk = unit([d[i] + hook[i]*k*0.5 for i in range(3)])
        L = fl*T; ww = max(0.12, fw*w)
        q = [p[i] + dk[i]*L for i in range(3)]
        ov = 0.07
        c = [(p[i] + q[i])/2 - dk[i]*ov/2 for i in range(3)]
        Lc = L + ov
        u = PU + variant*4 + k
        uvs = {f: {'uv': [u, PV], 'uv_size': [1, 4]} for f in ('north', 'east', 'south', 'west')}
        uvs['up'] = {'uv': [u, PV], 'uv_size': [1, 1]}
        uvs['down'] = {'uv': [u, PV + 3], 'uv_size': [1, 1]}
        cubes.append({'name': f'{name}_{k}', 'origin': [round(c[0]-ww/2, 4), round(c[1]-Lc/2, 4), round(c[2]-ww/2, 4)],
                      'size': [round(ww, 4), round(Lc, 4), round(ww, 4)], 'pivot': [round(x, 4) for x in c],
                      'rotation': rot_for(dk), 'uv': uvs})
        p = q
    return cubes

def row(zones, ylip, down, bone, tag, front=None):
    n = 0
    for side in (1, -1):
        for (z0, z1, hw, y) in zones:
            z = z0 - rnd.uniform(0.05, 0.4)
            while z > z1 + 0.2:
                if rnd.random() > 0.07:
                    fang = z < -163.6 and rnd.random() < 0.22
                    T = (rnd.uniform(2.0, 2.5) if fang else rnd.uniform(0.75, 1.55)) * SCALE * (0.9 if down < 0 else 1.0)
                    w = min(0.58, max(0.28, 0.27 + 0.13*T/1.5 + rnd.uniform(-0.04, 0.05)))
                    root = [side*(hw - 0.28 + rnd.uniform(-0.12, 0.1)), y + down*(0.14 + rnd.uniform(-0.06, 0.08)), z]
                    B[bone]['cubes'] += tooth(root, down, (side, 0.0), (0.0, -1.0), T, w, rnd.uniform(4, 18), f'tooth_{tag}{n}', rnd.choice((0, 0, 1, 1, 2, 3)))
                    n += 1
                z -= rnd.uniform(0.5, 0.78)
    if front:
        zf, hwf, yf = front
        x = -hwf + rnd.uniform(0.15, 0.35)
        while x < hwf - 0.15:
            if rnd.random() > 0.07:
                T = rnd.uniform(0.9, 1.7) * SCALE * (0.9 if down < 0 else 1.0)
                w = min(0.55, max(0.28, 0.27 + 0.13*T/1.5))
                root = [x, yf + down*0.14, zf + 0.28 + rnd.uniform(-0.08, 0.08)]
                B[bone]['cubes'] += tooth(root, down, (0.0, -1.0), (1.0, 0.0), T, w, rnd.uniform(4, 16), f'tooth_{tag}{n}', rnd.choice((0, 1, 2, 3)))
                n += 1
            x += rnd.uniform(0.5, 0.75)
    return n

nu = row([(-156.3, -162.05, 4.0, 34.6), (-162.05, -166.05, 3.0, 34.6), (-166.05, -167.4, 2.25, 34.1)], 34.6, 1, 'drogon2', 'u',
         front=(-167.55, 2.0, 34.1))
nl = row([(-157.05, -162.05, 3.5, 34.4), (-162.05, -166.5, 2.6, 34.3)], 34.4, -1, 'jaw', 'l',
         front=(-166.65, 2.35, 34.3))
# snaggle teeth: a few lower teeth splay out past the upper lip, visible with the mouth shut
ns = 0
for side in (1, -1):
    for (za, zb, hw, y, cnt) in ((-165.6, -162.6, 2.6, 34.3, 2), (-161.4, -158.2, 3.5, 34.4, 1)):
        for z in sorted(rnd.uniform(zb, za) for _ in range(cnt)):
            T = rnd.uniform(1.5, 1.95) * SCALE
            root = [side*(hw - 0.12), y - 0.1, z]
            B['jaw']['cubes'] += tooth(root, -1, (side, 0.0), (0.0, -1.0), T, rnd.uniform(0.4, 0.5), rnd.uniform(6, 14), f'tooth_s{ns}', rnd.choice((1, 2)), to_deg=rnd.uniform(40, 54))
            ns += 1
json.dump(geo, open(out_geo, 'w'), indent=1)
print('upper', nu, 'lower', nl, 'teeth;', 3*(nu+nl), 'cubes')
