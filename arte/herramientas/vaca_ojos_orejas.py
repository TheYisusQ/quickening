"""Anade a la vaca adulta de Blockbench (sacada de Minecraft, con los cubos de orejas, parpados y
pupilas ya puestos a mano) la textura editada y los huesos propios de esas piezas.

Uso: python arte/herramientas/vaca_ojos_orejas.py <entrada.bbmodel> <salida.bbmodel> <salida.png>

Los cambios de textura estan en textura_animal.py (tipo vaca), que comparte con la cria; sin
dependencias fuera de la biblioteca estandar.
"""
import json, base64, uuid, copy, sys, os
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import textura_animal as textura_vaca

src, out_model, out_png = sys.argv[1:4]
d = json.load(open(src))
ancho, alto, pix = textura_vaca.leer_png(base64.b64decode(d['textures'][0]['source'].split(',', 1)[1]))
png = textura_vaca.escribir_png(*textura_vaca.editar('vaca', ancho, alto, pix))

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
    'right_ear':    [4, 21, -9],         # raíz: cara interior, borde de atrás, a media altura
    'left_ear':     [-4, 21, -9],
    'right_eyelid': [3, 22, -14.1],      # borde de arriba: escalar en Y cierra el ojo
    'left_eyelid':  [-3, 22, -14.1],
    'right_pupil':  [3.5, 20.5, -14.05], # centro de la pupila
    'left_pupil':   [-3.5, 20.5, -14.05],
}
# Orejas hacia los lados en reposo, con el rosa hacia delante y un poco abajo (0.27.1)
ROT = {'right_ear': [-38.5, -66.7, 20.9], 'left_ear': [-38.5, 66.7, -20.9]}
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
        g['name'] = name; g['uuid'] = str(uuid.uuid4()); g['origin'] = PIV[name]; g['rotation'] = ROT.get(name, [0, 0, 0])
        d['groups'].append(g)
        new_children.append({'uuid': g['uuid'], 'isOpen': True, 'children': [c]})
    else:
        new_children.append(c)
head_node['children'] = new_children

d['textures'][0]['source'] = 'data:image/png;base64,' + base64.b64encode(png).decode()
with open(out_png, 'wb') as f:
    f.write(png)
json.dump(d, open(out_model, 'w'), indent='\t')
print('ok')
