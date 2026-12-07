"""Crea arte/blockbench/vaca_cria/vaca_cria.bbmodel con el modelo de la cria de vaca de Minecraft 26.3.

Uso: python arte/herramientas/vaca_cria_bbmodel.py <cow_temperate_baby.png> <salida.bbmodel> <salida.png>

La geometria es la de BabyCowModel.createBodyLayer() (26.3), copiada a mano en PIEZAS. La textura
es la de la cria templada del jar del cliente (assets/minecraft/textures/entity/cow/cow_temperate_baby.png)
con los cambios de textura_animal (tipo vaca_cria) (los mismos que la adulta): ojos en blanco, orejas
pintadas convertidas en pelo, orejas modeladas con el dibujo en la cara interior, parpado y pupila.

Piezas nuevas, cada una en su hueso hijo de head (como en la adulta):
- right_ear/left_ear: caja 1x2x2 sobre la oreja pintada, pivote en la raiz (en la cara pegada a
  la cabeza, en el borde de atras y a media altura: al girar, la raiz se queda en la cabeza) y la misma rotacion de reposo que la adulta: salen hacia los lados con el rosa delante.
- right_eyelid/left_eyelid: el ojo de la cria dobla la esquina de la cabeza (una columna delante y
  otra en el lado), asi que el parpado es un cubo en la esquina con cara delante y cara de lado;
  pivote en el borde de arriba (escalar en Y lo cierra hacia abajo).
- right_pupil/left_pupil: 1x1 en la columna de delante, pivote en el centro.

Paso de Java a Blockbench, como en la vaca adulta: X -> -X, Y -> 24 - Y (Z igual). Una caja de Java
en la pieza con desplazamiento (ox, oy, oz) y addBox(x, y, z, w, h, d) queda en Blockbench con
from = (-(ox+x+w), 24-(oy+y+h), oz+z) y to = (-(ox+x), 24-(oy+y), oz+z+d); el pivote del hueso
es (-ox, 24-oy, oz). Las cajas con mirror() de Java llevan mirror_uv.
"""
import base64
import json
import os
import sys
import uuid

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import textura_animal as textura_vaca  # noqa: E402

NS = uuid.UUID('6d1f5c2a-7b0e-4c55-9a1e-3c2b8f0a4d11')

# hueso: (desplazamiento de la pieza, [(nombre, texOffs, caja x y z w h d, mirror)])
PIEZAS = [
    ('head', (0.0, 13.569, -5.1667), [
        ('head', (0, 18), (-3.0, -4.569, -4.8333, 6, 6, 5), False),
        ('left_horn', (8, 29), (3.0, -5.569, -3.8333, 1, 2, 1), False),
        ('right_horn', (4, 29), (-4.0, -5.569, -3.8333, 1, 2, 1), True),
        ('muzzle', (12, 29), (-2.0, -1.569, -5.8333, 4, 3, 1), False),
    ]),
    ('body', (3.0, 19.0, -5.0), [('body', (0, 0), (-7.0, -7.0, -1.0, 8, 6, 12), False)]),
    ('right_front_leg', (-2.5, 18.0, -3.5), [('leg', (22, 18), (-1.5, 0.0, -1.5, 3, 6, 3), False)]),
    ('left_front_leg', (2.5, 18.0, -3.5), [('leg', (34, 18), (-1.5, 0.0, -1.5, 3, 6, 3), False)]),
    ('right_hind_leg', (-2.5, 18.0, 3.5), [('leg', (22, 27), (-1.5, 0.0, -1.5, 3, 6, 3), False)]),
    ('left_hind_leg', (2.5, 18.0, 3.5), [('leg', (34, 27), (-1.5, 0.0, -1.5, 3, 6, 3), False)]),
]


# Piezas nuevas, ya en coordenadas de Blockbench: (hueso, cubo, pivote, rotacion, caras)
OREJA_ROT = [-38.5, -66.7, 20.9]  # la de la adulta (derecha); la izquierda en espejo


def caras_planas(delante, lado):
    """UV por cara: la de delante (north) y las de los lados con su pixel; el resto, delante."""
    f = {k: {'uv': [delante, 40, delante + 1, 41], 'texture': 0} for k in ('north', 'south', 'up', 'down')}
    for k in ('east', 'west'):
        f[k] = {'uv': [lado, 40, lado + 1, 41], 'texture': 0}
    return f


def piezas_nuevas():
    out = []
    for lado, s in (('right', 1), ('left', -1)):
        ox = 0 if s == 1 else 8
        x0, x1 = (3, 4) if s == 1 else (-4, -3)
        out.append((lado + '_ear', {'from': [x0, 12, -8], 'to': [x1, 14, -6], 'uv_offset': [ox, 40],
                                    'faces': faces(ox, 40, 1, 2, 2, False), 'box_uv': True},
                    [3 * s, 13, -6], [OREJA_ROT[0], OREJA_ROT[1] * s, OREJA_ROT[2] * s]))
        ex0, ex1 = (2, 3.05) if s == 1 else (-3.05, -2)
        out.append((lado + '_eyelid', {'from': [ex0, 13, -10.05], 'to': [ex1, 14, -9], 'faces': caras_planas(16, 17),
                                       'box_uv': False}, [2.5 * s, 14, -9.5], [0, 0, 0]))
        px0, px1 = (2, 3) if s == 1 else (-3, -2)
        out.append((lado + '_pupil', {'from': [px0, 12, -10.03], 'to': [px1, 13, -10], 'faces': caras_planas(18, 18),
                                      'box_uv': False}, [2.5 * s, 12.5, -10.015], [0, 0, 0]))
    return out


def r(v):
    v = round(v, 4)
    return int(v) if v == int(v) else v


def uid(*parts):
    return str(uuid.uuid5(NS, '/'.join(parts)))


def faces(u, v, w, h, d, mirror):
    """UV por cara de una caja en box UV, como las guarda Blockbench."""
    if not mirror:
        f = {
            'north': [u + d, v + d, u + d + w, v + d + h],
            'east': [u, v + d, u + d, v + d + h],
            'south': [u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h],
            'west': [u + d + w, v + d, u + 2 * d + w, v + d + h],
            'up': [u + d + w, v + d, u + d, v],
            'down': [u + d + 2 * w, v, u + d + w, v + d],
        }
    else:
        f = {
            'north': [u + d + w, v + d, u + d, v + d + h],
            'east': [u + 2 * d + w, v + d, u + d + w, v + d + h],
            'south': [u + 2 * d + 2 * w, v + d, u + 2 * d + w, v + d + h],
            'west': [u + d, v + d, u, v + d + h],
            'up': [u + d, v + d, u + d + w, v],
            'down': [u + d + w, v, u + d + 2 * w, v + d],
        }
    return {k: {'uv': [r(x) for x in uv], 'texture': 0} for k, uv in f.items()}


def main(tex_path, out, out_png):
    with open(tex_path, 'rb') as f:
        ancho, alto, pix = textura_vaca.leer_png(f.read())
    png = textura_vaca.escribir_png(*textura_vaca.editar('vaca_cria', ancho, alto, pix))
    with open(out_png, 'wb') as f:
        f.write(png)
    elements, groups, outliner = [], [], []
    for bone, (ox, oy, oz), cubes in PIEZAS:
        pivot = [r(-ox), r(24 - oy), r(oz)]
        children = []
        for name, (u, v), (x, y, z, w, h, d), mirror in cubes:
            e = {
                'name': name, 'box_uv': True, 'render_order': 'default', 'locked': False,
                'export': True, 'scope': 0, 'allow_mirror_modeling': True,
                'from': [r(-(ox + x + w)), r(24 - (oy + y + h)), r(oz + z)],
                'to': [r(-(ox + x)), r(24 - (oy + y)), r(oz + z + d)],
                'autouv': 0, 'color': 0, 'origin': pivot,
                'uv_offset': [u, v], 'faces': faces(u, v, w, h, d, mirror),
                'type': 'cube', 'uuid': uid(bone, name),
            }
            if mirror:
                e['mirror_uv'] = True
            elements.append(e)
            children.append(e['uuid'])
        g = {
            'name': bone, 'uuid': uid('grupo', bone), 'export': True, 'locked': False, 'scope': 0,
            'selected': False, 'visibility': True, '_static': {'properties': {}, 'temp_data': {}},
            'origin': pivot, 'rotation': [0, 0, 0], 'color': 0, 'children': [], 'reset': False,
            'shade': True, 'mirror_uv': False, 'autouv': 0, 'isOpen': True, 'primary_selected': False,
        }
        groups.append(g)
        if bone == 'head':
            for name, cubo, piv, rot in piezas_nuevas():
                e = {'name': name, 'render_order': 'default', 'locked': False, 'export': True, 'scope': 0,
                     'allow_mirror_modeling': True, 'autouv': 0, 'color': 0, 'origin': piv,
                     'type': 'cube', 'uuid': uid('head', name)}
                e.update(cubo)
                elements.append(e)
                sub = dict(g, name=name, uuid=uid('grupo', name), origin=piv, rotation=rot)
                groups.append(sub)
                children.append({'uuid': sub['uuid'], 'isOpen': True, 'children': [e['uuid']]})
        outliner.append({'uuid': g['uuid'], 'isOpen': True, 'children': children})
    model = {
        'meta': {'format_version': '5.0', 'model_format': 'geckolib_model', 'box_uv': True},
        'name': 'vaca_cria',
        'model_identifier': 'vaca_cria',
        'visible_box': [1, 1.5, 0],
        'variable_placeholders': '',
        'multi_file_ruleset': '',
        'variable_placeholder_buttons': [],
        'timeline_setups': [],
        'unhandled_root_fields': {},
        'geckolib_modid': 'quickening_wildlife',
        'geckolib_filepath_cache': {},
        'resolution': {'width': 64, 'height': 64},
        'elements': elements,
        'groups': groups,
        'outliner': outliner,
        'textures': [{
            'name': 'vaca_cria.png', 'relative_path': 'vaca_cria.png', 'folder': '', 'namespace': '',
            'id': '0', 'group': '', 'scope': 0, 'width': 64, 'height': 64, 'uv_width': 64, 'uv_height': 64,
            'particle': True, 'use_as_default': False, 'layers_enabled': False, 'sync_to_project': '',
            'file_format': 'png', 'render_mode': 'default', 'render_sides': 'auto', 'wrap_mode': 'limited',
            'pbr_channel': 'color', 'fps': 7, 'force_translucent': False, 'frame_time': 1,
            'frame_order_type': 'loop', 'frame_order': '', 'frame_interpolate': False, 'visible': True,
            'internal': True, 'saved': True, 'uuid': uid('textura'),
            'source': 'data:image/png;base64,' + base64.b64encode(png).decode('ascii'),
        }],
        'geckolib_model_type': 'Entity',
    }
    with open(out, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(model, f, indent='\t')
        f.write('\n')
    print('ok:', len(elements), 'cubos,', len(groups), 'huesos')


if __name__ == '__main__':
    main(*sys.argv[1:4])
