import json, base64, io, uuid, copy, sys
from PIL import Image
src, out_model, out_png = sys.argv[1:4]
d = json.load(open(src))
im = Image.open(io.BytesIO(base64.b64decode(d['textures'][0]['source'].split(',',1)[1]))).convert('RGBA')
px = im.load()
orig = im.copy(); op = orig.load()

# 1) Ojos: zona 2x2 de cada ojo en blanco (cara frontal de la cabeza)
for x in (6, 7, 12, 13):
    for y in (8, 9):
        px[x, y] = (255, 255, 255, 255)

# 2) Guardar los dibujos de las orejas antes de taparlos
ear_r = [[op[1 + c, 7 + r] for c in range(3)] for r in range(4)]   # lado este (derecha de la vaca)
ear_l = [[op[16 + c, 7 + r] for c in range(3)] for r in range(4)]  # lado oeste (izquierda)
# Pelaje normal donde estaban: copia de las filas de pelo de debajo
for x0 in (1, 16):
    for r in range(4):
        for c in range(3):
            px[x0 + c, 7 + r] = op[x0 + c, 11 + (r % 3)]

FUR = [op[20 + c, 10 + r] for r in range(4) for c in range(6)]  # pelo de la nuca
def fur(i): return FUR[i % len(FUR)]

def ear_region(ox, oy, inner, inner_face):
    # caja 1x4x3 en box UV: d=3, w=1, h=4
    k = 0
    for y in range(oy, oy + 7):
        for x in range(ox, ox + 8):
            px[x, y] = fur(k); k += 5
    # El rosa va en la cara interior (la que mira a la cabeza), en espejo para que
    # siga apuntando hacia delante; la exterior queda de pelo.
    fx = ox if inner_face == 'east' else ox + 4
    for r in range(4):
        for c in range(3):
            px[fx + c, oy + 3 + r] = inner[r][2 - c]
ear_region(0, 40, ear_r, 'west')   # oreja derecha (+x): cara interior = oeste
ear_region(8, 40, ear_l, 'east')   # oreja izquierda (-x): cara interior = este
# Párpado (2x1, mismo gris que el ojo de Minecraft) y pupila (negra)
px[16, 40] = op[6, 8]; px[17, 40] = op[7, 8]
px[18, 40] = (0, 0, 0, 255)

def box_faces(ox, oy, w, h, dd):
    return {
        'north': {'uv': [ox+dd, oy+dd, ox+dd+w, oy+dd+h], 'texture': 0},
        'east':  {'uv': [ox, oy+dd, ox+dd, oy+dd+h], 'texture': 0},
        'south': {'uv': [ox+2*dd+w, oy+dd, ox+2*dd+2*w, oy+dd+h], 'texture': 0},
        'west':  {'uv': [ox+dd+w, oy+dd, ox+2*dd+w, oy+dd+h], 'texture': 0},
        'up':    {'uv': [ox+dd+w, oy+dd, ox+dd, oy], 'texture': 0},
        'down':  {'uv': [ox+dd+2*w, oy, ox+dd+w, oy+dd], 'texture': 0},
    }
def flat_faces(u0, u1, v0=40):
    f = {k: {'uv': [u0, v0, u1, v0+1], 'texture': 0} for k in ('north', 'south', 'up', 'down')}
    for k in ('east', 'west'):
        f[k] = {'uv': [u0, v0, u0+1, v0+1], 'texture': 0}
    return f

PIV = {
    'right_ear':    [4, 22.5, -9.5],     # raíz: cara interior, arriba y atrás
    'left_ear':     [-4, 22.5, -9.5],
    'right_eyelid': [3, 22, -14.1],      # borde de arriba: escalar en Y cierra el ojo
    'left_eyelid':  [-3, 22, -14.1],
    'right_pupil':  [3.5, 20.5, -14.05], # centro de la pupila
    'left_pupil':   [-3.5, 20.5, -14.05],
}
els = {e['name']: e for e in d['elements']}
for n, p in PIV.items():
    e = els[n]
    e['origin'] = p
    if n.endswith('ear'):
        e['box_uv'] = True; e['autouv'] = 0
        ox = 0 if n.startswith('right') else 8
        e['uv_offset'] = [ox, 40]
        e['faces'] = box_faces(ox, 40, 1, 4, 3)
    elif n.endswith('eyelid'):
        e['box_uv'] = False; e['autouv'] = 0; e.pop('uv_offset', None)
        e['faces'] = flat_faces(16, 18)
    else:
        e['box_uv'] = False; e['autouv'] = 0; e.pop('uv_offset', None)
        e['faces'] = flat_faces(18, 19)

# Huesos propios (GeckoLib anima huesos, no cubos), hijos de head
head_g = next(g for g in d['groups'] if g['name'] == 'head')
head_node = next(o for o in d['outliner'] if isinstance(o, dict) and o['uuid'] == head_g['uuid'])
new_children = []
for c in head_node['children']:
    name = next((e['name'] for e in d['elements'] if e['uuid'] == c), None)
    if name in PIV:
        g = copy.deepcopy(head_g)
        g['name'] = name; g['uuid'] = str(uuid.uuid4()); g['origin'] = PIV[name]; g['rotation'] = [0, 0, 0]
        d['groups'].append(g)
        new_children.append({'uuid': g['uuid'], 'isOpen': True, 'children': [c]})
    else:
        new_children.append(c)
head_node['children'] = new_children

buf = io.BytesIO(); im.save(buf, 'PNG')
d['textures'][0]['source'] = 'data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode()
im.save(out_png)
json.dump(d, open(out_model, 'w'), indent='\t')
print('ok')
