import json, math, sys, base64, io
from PIL import Image, ImageDraw
d = json.load(open(sys.argv[1])); out = sys.argv[2]; yaw = math.radians(float(sys.argv[3])); pitch = math.radians(float(sys.argv[4]))
tex = Image.open(io.BytesIO(base64.b64decode(d['textures'][0]['source'].split(',',1)[1]))).convert('RGBA').load()
groups = {g['uuid']: g for g in d['groups']}
el_group = {}
def walk(nodes, chain):
    for n in nodes:
        if isinstance(n, dict): walk(n['children'], chain + [groups[n['uuid']]])
        else: el_group[n] = chain
walk(d['outliner'], [])
def rot(p, g):
    o = g['origin']; rx, ry, rz = [math.radians(a) for a in g.get('rotation', [0,0,0])]
    x, y, z = p[0]-o[0], p[1]-o[1], p[2]-o[2]
    y, z = y*math.cos(rx) - z*math.sin(rx), y*math.sin(rx) + z*math.cos(rx)
    return [x+o[0], y+o[1], z+o[2]]
S = 22
def proj(p):
    x, y, z = p
    x, z = x*math.cos(yaw) - z*math.sin(yaw), x*math.sin(yaw) + z*math.cos(yaw)
    y, z = y*math.cos(pitch) - z*math.sin(pitch), y*math.sin(pitch) + z*math.cos(pitch)
    return (400 - x*S, 700 - y*S, z)
# face: (corner at uv start, u axis, v axis) using from/to
def face_geo(f, t, k):
    (x0,y0,z0),(x1,y1,z1) = f, t
    if k == 'north': return (x1,y1,z0), (x0-x1,0,0), (0,y0-y1,0)
    if k == 'south': return (x0,y1,z1), (x1-x0,0,0), (0,y0-y1,0)
    if k == 'east':  return (x1,y1,z1), (0,0,z0-z1), (0,y0-y1,0)
    if k == 'west':  return (x0,y1,z0), (0,0,z1-z0), (0,y0-y1,0)
    if k == 'up':    return (x1,y1,z0), (x0-x1,0,0), (0,0,z1-z0)
    if k == 'down':  return (x1,y0,z1), (x0-x1,0,0), (0,0,z0-z1)
quads = []
for e in d['elements']:
    for k, fc in e['faces'].items():
        u1, v1, u2, v2 = fc['uv']
        base, ua, va = face_geo(e['from'], e['to'], k)
        nu, nv = abs(u2-u1), abs(v2-v1)
        su = 1 if u2 >= u1 else -1; sv = 1 if v2 >= v1 else -1
        steps_u = max(1, round(nu)); steps_v = max(1, round(nv))
        for i in range(steps_u):
            for j in range(steps_v):
                tu = int(math.floor(u1 + su*(i+0.5)*nu/steps_u)); tv = int(math.floor(v1 + sv*(j+0.5)*nv/steps_v))
                if not (0 <= tu < 64 and 0 <= tv < 64): continue
                c = tex[tu, tv]
                if c[3] == 0: continue
                pts = []
                for a, b in ((i, j), (i+1, j), (i+1, j+1), (i, j+1)):
                    p = [base[n] + ua[n]*a/steps_u + va[n]*b/steps_v for n in range(3)]
                    for g in reversed(el_group[e['uuid']]): p = rot(p, g)
                    pts.append(proj(p))
                quads.append((sum(q[2] for q in pts)/4, [(q[0], q[1]) for q in pts], c))
quads.sort(key=lambda q: -q[0])
im = Image.new('RGBA', (800, 900), (90, 140, 200, 255)); dr = ImageDraw.Draw(im)
for _, pts, c in quads: dr.polygon(pts, fill=c)
im.save(out)
