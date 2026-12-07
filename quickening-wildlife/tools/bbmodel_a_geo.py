"""Convierte un modelo de Blockbench (.bbmodel, formato GeckoLib) a un geo.json de GeckoLib 5.

Uso: python bbmodel_a_geo.py <entrada.bbmodel> <salida.geo.json> <identificador>
Ejemplo:
    python quickening-wildlife/tools/bbmodel_a_geo.py arte/blockbench/vaca/vaca.bbmodel \
        quickening-wildlife/src/main/resources/assets/quickening_wildlife/geckolib/models/entity/cow.geo.json cow

Sigue el mismo convenio que la exportacion "Bedrock/GeckoLib" de Blockbench:
- pivote del hueso: [-x, y, z]
- rotacion del hueso: [-rx, -ry, rz]
- origen del cubo: [-to.x, from.y, from.z], tamano: to - from
- box UV: "uv": [u, v] (y "mirror" si el cubo tiene mirror_uv)
- UV por cara: {"uv": [u0, v0], "uv_size": [du, dv]}; arriba y abajo van al reves, como en Blockbench
No incluye la textura (la vaca la compone el mod en tiempo de ejecucion).
"""
import json
import sys


def num(v):
    v = round(float(v), 4)
    return int(v) if v == int(v) else v


def vec(v):
    return [num(x) for x in v]


def main(src, out, ident):
    with open(src, encoding='utf-8') as f:
        d = json.load(f)
    tw = d['resolution']['width']
    th = d['resolution']['height']
    groups = {g['uuid']: g for g in d['groups']}
    elements = {e['uuid']: e for e in d['elements']}
    bones = []

    def cube(e):
        fr, to = e['from'], e['to']
        c = {
            'origin': vec([-to[0], fr[1], fr[2]]),
            'size': vec([to[i] - fr[i] for i in range(3)]),
        }
        rot = e.get('rotation') or [0, 0, 0]
        if any(rot):
            c['pivot'] = vec([-e['origin'][0], e['origin'][1], e['origin'][2]])
            c['rotation'] = vec([-rot[0], -rot[1], rot[2]])
        if e.get('inflate'):
            c['inflate'] = num(e['inflate'])
        if e.get('box_uv', d['meta'].get('box_uv', False)):
            off = e.get('uv_offset')
            if off is None:
                # Sin uv_offset: se deduce de la cara este (u) y de la de arriba (v)
                faces = e['faces']
                off = [min(faces['east']['uv'][0], faces['east']['uv'][2]), min(faces['up']['uv'][1], faces['up']['uv'][3])]
            c['uv'] = vec(off)
            if e.get('mirror_uv'):
                c['mirror'] = True
        else:
            uv = {}
            for k, face in e['faces'].items():
                if face.get('texture') is None:
                    continue
                u0, v0, u1, v1 = face['uv']
                entry = {'uv': vec([u0, v0]), 'uv_size': vec([u1 - u0, v1 - v0])}
                if k in ('up', 'down'):
                    entry = {'uv': vec([u1, v1]), 'uv_size': vec([u0 - u1, v0 - v1])}
                uv[k] = entry
            c['uv'] = uv
        return c

    def walk(nodes, parent):
        for n in nodes:
            if not isinstance(n, dict):
                continue
            g = groups[n['uuid']]
            b = {'name': g['name']}
            if parent:
                b['parent'] = parent
            b['pivot'] = vec([-g['origin'][0], g['origin'][1], g['origin'][2]])
            rot = g.get('rotation') or [0, 0, 0]
            if any(rot):
                b['rotation'] = vec([-rot[0], -rot[1], rot[2]])
            cubes = [cube(elements[c]) for c in n['children'] if not isinstance(c, dict) and elements[c].get('export', True)]
            if cubes:
                b['cubes'] = cubes
            bones.append(b)
            walk(n['children'], g['name'])

    walk(d['outliner'], None)
    geo = {
        'format_version': '1.12.0',
        'minecraft:geometry': [{
            'description': {
                'identifier': 'geometry.' + ident,
                'texture_width': tw,
                'texture_height': th,
                'visible_bounds_width': 3,
                'visible_bounds_height': 2.5,
                'visible_bounds_offset': [0, 0.75, 0],
            },
            'bones': bones,
        }],
    }
    with open(out, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(geo, f, indent='\t')
        f.write('\n')
    print('ok:', len(bones), 'huesos')


if __name__ == '__main__':
    main(*sys.argv[1:4])
