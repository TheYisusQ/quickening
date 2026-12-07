"""Crea los proyectos de Blockbench (GeckoLib) de la oveja y el cerdo animados, adultos y crias, con
la geometria de Minecraft 26.3 y las piezas nuevas (orejas, parpados y pupilas), como la vaca.

Uso: python arte/herramientas/animal_bbmodel.py <tipo> <textura.png> <salida.bbmodel> <salida.png> [<capa.png>]

<tipo>: oveja, oveja_cria, cerdo, cerdo_frio o cerdo_cria. <textura.png> es la de Minecraft (sheep.png,
sheep_baby.png, pig_temperate.png, pig_cold.png, pig_temperate_baby.png); <salida.png> recibe la
textura editada (textura_animal.py). <capa.png> es la de la capa extra, que va como segunda textura
del proyecto: la lana (sheep_wool.png, sheep_wool_baby.png) o la montura (saddle.png).

Geometria copiada a mano de los modelos de 26.3 (en PIEZAS):
- Oveja: SheepModel (QuadrupedModel.createBodyMesh(12, false, true) con cabeza 6x6x8 y cuerpo
  8x16x6) y SheepFurModel (la lana: cabeza 6x6x6 +0.6, cuerpo +1.75, patas 4x6x4 +0.5).
- Cria de oveja: BabySheepModel; su lana es la misma geometria (SHEEP_BABY_WOOL usa la capa del cuerpo).
- Cerdo: PigModel (createBodyMesh(6, true, false), cabeza 8x8x8 con hocico 4x3x1); la montura es el
  mismo modelo inflado 0.5 (PIG_SADDLE). Cerdo frio: ColdPigModel (el cuerpo lleva ademas el pelo,
  10x16x8 +0.5 en (28,32)).
- Cria de cerdo: BabyPigModel (textura de 32x32; aqui se declara de 64x64 y la original va arriba a
  la izquierda, como la compone el mod). Sin montura (Minecraft no la dibuja en las crias).

Las capas extra van en huesos propios, hijos del hueso al que siguen (wool_head en head, wool_body en
body, wool_<pata> en cada pata; saddle_* igual), asi se mueven con el. El mod los oculta en la pasada
normal y los dibuja aparte con su textura (y el tinte de la lana).

Paso de Java a Blockbench, como la vaca: X -> -X, Y -> 24 - Y (Z igual); las rotaciones de las piezas
cambian de signo en X e Y. Una caja de Java en la pieza con desplazamiento (ox, oy, oz) y addBox(x, y,
z, w, h, d) queda con from = (-(ox+x+w), 24-(oy+y+h), oz+z) y to = (-(ox+x), 24-(oy+y), oz+z+d); el
pivote del hueso es (-ox, 24-oy, oz). Las cajas con mirror() de Java llevan mirror_uv.
"""
import base64
import json
import math
import os
import sys
import uuid

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import textura_animal  # noqa: E402

NS = uuid.UUID('2b5e9f04-8a61-4f0c-b7d3-91c4e6a8f215')
LEGS = ['right_hind_leg', 'left_hind_leg', 'right_front_leg', 'left_front_leg']


def legs(size, mirror_left, mirror_right, uv=(0, 16), inflate=0.0, z_front=-5, z_hind=7, prefix='', tex=0):
    """QuadrupedModel.createLegs: (hueso, desplazamiento, cubos)."""
    out = []
    for name, x, z in [('right_hind_leg', -3, z_hind), ('left_hind_leg', 3, z_hind),
                       ('right_front_leg', -3, z_front), ('left_front_leg', 3, z_front)]:
        mirror = mirror_left if name.startswith('left') else mirror_right
        out.append((prefix + name, (x, 24 - size, z), 0,
                    [('leg', uv, (-2, 0, -2, 4, size, 4), mirror, inflate, tex)]))
    return out


# Cada pieza: (hueso, desplazamiento Java, xRot Java en grados, [(cubo, texOffs, caja, mirror, inflate, textura)], hijos)
def pieza(nombre, off, rot, cubos, hijos=()):
    return {'nombre': nombre, 'off': off, 'rot': rot, 'cubos': cubos, 'hijos': list(hijos)}


def capa(prefijo, piezas_capa):
    """Huesos de capa: mismo desplazamiento y giro que el hueso al que siguen."""
    return {p['nombre']: pieza(prefijo + p['nombre'], p['off'], p['rot'], p['cubos']) for p in piezas_capa}


def oveja():
    base = [pieza('head', (0, 6, -8), 0, [('head', (0, 0), (-3, -4, -6, 6, 6, 8), False, 0, 0)]),
            pieza('body', (0, 5, 2), 90, [('body', (28, 8), (-4, -10, -7, 8, 16, 6), False, 0, 0)])]
    base += [pieza(n, o, r, c) for n, o, r, c in legs(12, False, True)]
    lana = [pieza('head', (0, 6, -8), 0, [('wool', (0, 0), (-3, -4, -4, 6, 6, 6), False, 0.6, 1)]),
            pieza('body', (0, 5, 2), 90, [('wool', (28, 8), (-4, -10, -7, 8, 16, 6), False, 1.75, 1)])]
    lana += [pieza(n, (o[0], 12, o[2]), r, c) for n, o, r, c in legs(6, False, False, inflate=0.5, tex=1)]
    return base, capa('wool_', lana)


def oveja_cria():
    base = [pieza('body', (0, 17, 0.5), 0, [('body', (0, 10), (-3, -2, -4.5, 6, 4, 9), False, 0, 0)]),
            pieza('head', (0, 15.5, -2.5), 0, [('head', (0, 0), (-2.5, -4.5, -3.5, 5, 5, 5), False, 0, 0)]),
            pieza('right_hind_leg', (-2, 19, 3), 0, [('leg', (0, 23), (-1, 0, -1, 2, 5, 2), False, 0, 0)]),
            pieza('left_hind_leg', (2, 19, 3), 0, [('leg', (24, 12), (-1, 0, -1, 2, 5, 2), False, 0, 0)]),
            pieza('right_front_leg', (-2, 19, -2), 0, [('leg', (8, 23), (-1, 0, -1, 2, 5, 2), False, 0, 0)]),
            pieza('left_front_leg', (2, 19, -2), 0, [('leg', (24, 5), (-1, 0, -1, 2, 5, 2), False, 0, 0)])]
    # La lana de la cria es la misma geometria con la otra textura
    lana = [pieza(p['nombre'], p['off'], p['rot'], [(n, uv, caja, m, inf, 1) for n, uv, caja, m, inf, _ in p['cubos']])
            for p in base]
    return base, capa('wool_', lana)


def cerdo(frio=False):
    cuerpo = [('body', (28, 8), (-5, -10, -7, 10, 16, 8), False, 0, 0)]
    if frio:
        cuerpo.append(('coat', (28, 32), (-5, -10, -7, 10, 16, 8), False, 0.5, 0))
    cabeza = [('head', (0, 0), (-4, -4, -8, 8, 8, 8), False, 0, 0), ('snout', (16, 16), (-2, 0, -9, 4, 3, 1), False, 0, 0)]
    base = [pieza('head', (0, 12, -6), 0, cabeza), pieza('body', (0, 11, 2), 90, cuerpo)]
    base += [pieza(n, o, r, c) for n, o, r, c in legs(6, True, False)]
    # Montura: PigModel inflado 0.5 entero (la textura de Minecraft solo pinta el cuerpo)
    montura = [pieza('head', (0, 12, -6), 0, [(n, uv, caja, m, 0.5, 1) for n, uv, caja, m, _, _ in cabeza]),
               pieza('body', (0, 11, 2), 90, [('body', (28, 8), (-5, -10, -7, 10, 16, 8), False, 0.5, 1)])]
    montura += [pieza(n, o, r, c) for n, o, r, c in legs(6, True, False, inflate=0.5, tex=1)]
    return base, capa('saddle_', montura)


def cerdo_cria():
    base = [pieza('body', (0, 19, 0.5), 0, [('body', (0, 0), (-3.5, -3, -4.5, 7, 6, 9), False, 0, 0)]),
            pieza('head', (0, 19, -2), 0, [('head', (0, 15), (-3.5, -5, -5, 7, 6, 6), False, 0.025, 0),
                                           ('snout', (6, 27), (-1.5, -1.975, -6, 3, 2, 1), False, 0.015, 0)]),
            pieza('left_front_leg', (2.5, 22, -3), 0, [('leg', (0, 0), (-1, 0, -1, 2, 2, 2), False, 0, 0)]),
            pieza('right_front_leg', (-2.5, 22, -3), 0, [('leg', (23, 0), (-1, 0, -1, 2, 2, 2), False, 0, 0)]),
            pieza('left_hind_leg', (2.5, 22, 4), 0, [('leg', (0, 4), (-1, 0, -1, 2, 2, 2), False, 0, 0)]),
            pieza('right_hind_leg', (-2.5, 22, 4), 0, [('leg', (23, 4), (-1, 0, -1, 2, 2, 2), False, 0, 0)])]
    return base, {}


# Piezas nuevas en coordenadas de Blockbench (lado derecho; el izquierdo, en espejo en X):
# oreja: (caja from, to, pivote, caja w h d para la UV); parpado: (from, to, pivote); pupila: igual.
# La oreja sale hacia el lado con la misma rotacion de reposo que la vaca.
OREJA_ROT = [-38.5, -66.7, 20.9]
NUEVAS = {
    # Oveja: oreja 1x3x3 sobre la pintada (columnas 4-6, filas 9-11 de la cabeza); ojo de 2x1 en la fila 10.
    'oveja': dict(oreja=([3, 18, -13], [4, 21, -10], [3, 19.5, -10], (1, 3, 3)),
                  parpado=([1, 19, -14.2], [3, 20, -14], [2, 20, -14.1]),
                  pupila=([2, 19, -14.1], [3, 20, -14], [2.5, 19.5, -14.05])),
    # Cria de oveja: no hay oreja pintada; una de 1x1x2 a la altura del ojo, detras de el. Ojo de 1 pixel.
    'oveja_cria': dict(oreja=([2.5, 11, -4.5], [3.5, 12, -2.5], [2.5, 11.5, -2.5], (1, 1, 2)),
                       parpado=([1.5, 10, -6.2], [2.5, 11, -6], [2, 11, -6.1]),
                       pupila=([1.5, 10, -6.1], [2.5, 11, -6], [2, 10.5, -6.05])),
    # Cerdo: oreja 1x4x3 sobre la pintada (columnas 4-6, filas 10-13); ojo de 2x1 en la fila 11.
    'cerdo': dict(oreja=([4, 10, -13], [5, 14, -10], [4, 12, -10], (1, 4, 3)),
                  parpado=([2, 12, -14.2], [4, 13, -14], [3, 13, -14.1]),
                  pupila=([3, 12, -14.1], [4, 13, -14], [3.5, 12.5, -14.05])),
    # Cria de cerdo: oreja 1x3x3 (columnas 2-4, filas 22-24); ojo de 1 pixel (la cabeza esta inflada 0.025).
    'cerdo_cria': dict(oreja=([3.5, 6, -6], [4.5, 9, -3], [3.5, 7.5, -3], (1, 3, 3)),
                       parpado=([1.5, 7, -7.25], [2.5, 8, -7.03], [2, 8, -7.14]),
                       pupila=([1.5, 7, -7.13], [2.5, 8, -7.03], [2, 7.5, -7.08])),
}
NUEVAS['cerdo_frio'] = NUEVAS['cerdo']
TIPOS = {'oveja': (oveja, 'oveja', 'oveja_lana'), 'oveja_cria': (oveja_cria, 'oveja_cria', 'oveja_lana_cria'),
         'cerdo': (cerdo, 'cerdo', None), 'cerdo_frio': (lambda: cerdo(True), 'cerdo', None),
         'cerdo_cria': (cerdo_cria, 'cerdo_cria', None)}


def r(v):
    v = round(v, 4)
    return int(v) if v == int(v) else v


def uid(*parts):
    return str(uuid.uuid5(NS, '/'.join(parts)))


def faces(u, v, w, h, d, mirror, tex=0):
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
    return {k: {'uv': [r(x) for x in uv], 'texture': tex} for k, uv in f.items()}


def caras_planas(u0, u1):
    """UV por cara (parpado y pupila): delante (north) de u0 a u1 en la fila 40; los lados, su primer pixel."""
    f = {k: {'uv': [u0, 40, u1, 41], 'texture': 0} for k in ('north', 'south', 'up', 'down')}
    for k in ('east', 'west'):
        f[k] = {'uv': [u0, 40, u0 + 1, 41], 'texture': 0}
    return f


def espejo(v):
    return [-v[0], v[1], v[2]]


def piezas_nuevas(tipo):
    n = NUEVAS[tipo]
    out = []
    for lado, s in (('right', 1), ('left', -1)):
        f, t, piv, (w, h, d) = n['oreja']
        ox = 0 if s == 1 else 8
        if s == -1:
            f, t, piv = [-t[0], f[1], f[2]], [-f[0], t[1], t[2]], espejo(piv)
        out.append((lado + '_ear', {'from': f, 'to': t, 'uv_offset': [ox, 40], 'faces': faces(ox, 40, w, h, d, False),
                                    'box_uv': True}, piv, [OREJA_ROT[0], OREJA_ROT[1] * s, OREJA_ROT[2] * s]))
        for nombre, (u0, u1) in (('eyelid', (16, 18)), ('pupil', (18, 19))):
            f, t, piv = n['parpado' if nombre == 'eyelid' else 'pupila']
            if s == -1:
                f, t, piv = [-t[0], f[1], f[2]], [-f[0], t[1], t[2]], espejo(piv)
            ancho = round(t[0] - f[0])
            out.append((lado + '_' + nombre, {'from': f, 'to': t, 'faces': caras_planas(u0, min(u1, u0 + max(1, ancho))),
                                             'box_uv': False}, piv, [0, 0, 0]))
    return out


def grupo(nombre, pivote, rot=(0, 0, 0)):
    return {'name': nombre, 'uuid': uid('grupo', nombre), 'export': True, 'locked': False, 'scope': 0,
            'selected': False, 'visibility': True, '_static': {'properties': {}, 'temp_data': {}},
            'origin': pivote, 'rotation': list(rot), 'color': 0, 'children': [], 'reset': False,
            'shade': True, 'mirror_uv': False, 'autouv': 0, 'isOpen': True, 'primary_selected': False}


def cubo(hueso, nombre, off, caja, uv, mirror, inflate, tex):
    ox, oy, oz = off
    x, y, z, w, h, d = caja
    e = {
        'name': nombre, 'box_uv': True, 'render_order': 'default', 'locked': False,
        'export': True, 'scope': 0, 'allow_mirror_modeling': True,
        'from': [r(-(ox + x + w)), r(24 - (oy + y + h)), r(oz + z)],
        'to': [r(-(ox + x)), r(24 - (oy + y)), r(oz + z + d)],
        'autouv': 0, 'color': 0, 'origin': [r(-ox), r(24 - oy), r(oz)],
        'uv_offset': list(uv), 'faces': faces(uv[0], uv[1], w, h, d, mirror, tex),
        'type': 'cube', 'uuid': uid(hueso, nombre),
    }
    if inflate:
        e['inflate'] = inflate
    if mirror:
        e['mirror_uv'] = True
    return e


def textura(nombre, png, i):
    return {
        'name': nombre, 'relative_path': nombre, 'folder': '', 'namespace': '',
        'id': str(i), 'group': '', 'scope': 0, 'width': 64, 'height': 64, 'uv_width': 64, 'uv_height': 64,
        'particle': i == 0, 'use_as_default': False, 'layers_enabled': False, 'sync_to_project': '',
        'file_format': 'png', 'render_mode': 'default', 'render_sides': 'auto', 'wrap_mode': 'limited',
        'pbr_channel': 'color', 'fps': 7, 'force_translucent': False, 'frame_time': 1,
        'frame_order_type': 'loop', 'frame_order': '', 'frame_interpolate': False, 'visible': True,
        'internal': True, 'saved': True, 'uuid': uid('textura', nombre),
        'source': 'data:image/png;base64,' + base64.b64encode(png).decode('ascii'),
    }


def editada(tipo, ruta):
    with open(ruta, 'rb') as f:
        a, h, p = textura_animal.leer_png(f.read())
    return textura_animal.escribir_png(*textura_animal.editar(tipo, a, h, p))


def main(tipo, tex_path, out, out_png, capa_path=None):
    hacer, tipo_tex, tipo_capa = TIPOS[tipo]
    base, capas = hacer()
    png = editada(tipo_tex, tex_path)
    with open(out_png, 'wb') as f:
        f.write(png)
    texturas = [textura(os.path.basename(out_png), png, 0)]
    if capa_path:
        capa_png = editada(tipo_capa, capa_path) if tipo_capa else open(capa_path, 'rb').read()
        texturas.append(textura(os.path.basename(capa_path), capa_png, 1))
    elements, groups, outliner = [], [], []

    def hueso(p, nodo_padre):
        ox, oy, oz = p['off']
        pivote = [r(-ox), r(24 - oy), r(oz)]
        g = grupo(p['nombre'], pivote, (-p['rot'], 0, 0))
        groups.append(g)
        hijos = []
        for nombre, uv, caja, mirror, inflate, tex in p['cubos']:
            e = cubo(p['nombre'], nombre, p['off'], caja, uv, mirror, inflate, tex)
            elements.append(e)
            hijos.append(e['uuid'])
        nodo = {'uuid': g['uuid'], 'isOpen': True, 'children': hijos}
        nodo_padre.append(nodo)
        return g, hijos

    raiz = []
    for p in base:
        g, hijos = hueso(p, raiz)
        if p['nombre'] in capas:
            c = capas[p['nombre']]
            # La capa es hija: su giro ya lo hereda del padre
            c = dict(c, rot=0)
            sub = []
            hueso(c, sub)
            hijos.append(sub[0])
        if p['nombre'] == 'head':
            for nombre, datos, piv, rot in piezas_nuevas(tipo):
                e = {'name': nombre, 'render_order': 'default', 'locked': False, 'export': True, 'scope': 0,
                     'allow_mirror_modeling': True, 'autouv': 0, 'color': 0, 'origin': piv,
                     'type': 'cube', 'uuid': uid('head', nombre)}
                e.update(datos)
                elements.append(e)
                sg = grupo(nombre, piv, rot)
                groups.append(sg)
                hijos.append({'uuid': sg['uuid'], 'isOpen': True, 'children': [e['uuid']]})
    outliner = raiz
    model = {
        'meta': {'format_version': '5.0', 'model_format': 'geckolib_model', 'box_uv': True},
        'name': tipo, 'model_identifier': tipo, 'visible_box': [1, 1.5, 0],
        'variable_placeholders': '', 'multi_file_ruleset': '', 'variable_placeholder_buttons': [],
        'timeline_setups': [], 'unhandled_root_fields': {}, 'geckolib_modid': 'quickening_wildlife',
        'geckolib_filepath_cache': {}, 'resolution': {'width': 64, 'height': 64},
        'elements': elements, 'groups': groups, 'outliner': outliner, 'textures': texturas,
        'geckolib_model_type': 'Entity',
    }
    with open(out, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(model, f, indent='\t')
        f.write('\n')
    print('ok:', len(elements), 'cubos,', len(groups), 'huesos')


if __name__ == '__main__':
    main(*sys.argv[1:])
