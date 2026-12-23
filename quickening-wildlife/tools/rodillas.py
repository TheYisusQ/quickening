"""Parte las patas de los modelos animados en dos tramos con rodilla (0.31.0).

Uso: python quickening-wildlife/tools/rodillas.py   (despues de geo_vanilla.py, colas.py y
bbmodel_a_geo.py, que escriben los modelos sin rodillas; si ya las tiene, no hace nada)

Cada pata (right_front_leg, left_front_leg, right_hind_leg, left_hind_leg) se corta por la mitad:
- el tramo de arriba se queda con el nombre (y su pivote, la cadera o el hombro);
- el de abajo es <pata>_lower, hijo del de arriba, con el pivote en la rodilla (el centro del corte):
  el carpo delante y el corvejon detras.
La textura sigue en box UV: el tramo de abajo toma las filas que le tocan (v + alto de arriba), asi
que con la pata recta el corte no se nota. La planta del tramo de abajo repite pelo del lado (solo se
ve desde debajo). Las patas son solo esos dos tramos: no hay cubo de rotula (desde la 0.40.0; si un
modelo aun lo tiene, sin_rotula() lo quita). Al doblarse puede verse una junta pequena en la rodilla.

Las capas que van en la pata (lana, montura, armadura, adornos: huesos <prefijo>_<pata>) se cortan
igual y su tramo de abajo cuelga del <pata>_lower.

Patas de menos de 4 pixeles no se cortan (la cria de cerdo).
"""
import json
import os

DIR = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'quickening_wildlife',
                   'geckolib', 'models', 'entity')
LEGS = ['right_front_leg', 'left_front_leg', 'right_hind_leg', 'left_hind_leg']
MIN = 4


def num(v):
    v = round(float(v), 4)
    return int(v) if v == int(v) else v


def cortar(cubo, y_corte):
    """Cubo en box UV -> (arriba, abajo) cortado a la altura y_corte (o None si no lo cruza)."""
    x, y, z = cubo['origin']
    w, h, d = cubo['size']
    if not (y < y_corte < y + h):
        return None
    hu = y + h - y_corte
    u, v = cubo['uv']
    arriba = dict(cubo, origin=[num(x), num(y_corte), num(z)], size=[num(w), num(hu), num(d)], uv=[u, v])
    abajo = dict(cubo, origin=[num(x), num(y), num(z)], size=[num(w), num(h - hu), num(d)], uv=[u, num(v + hu)])
    return arriba, abajo


def rodillas(ruta):
    with open(ruta, encoding='utf-8') as f:
        geo = json.load(f)
    huesos = geo['minecraft:geometry'][0]['bones']
    nombres = {b['name'] for b in huesos}
    if any(n.endswith('_lower') for n in nombres):
        return 'ya tiene'
    hechas = 0
    nuevos = []
    for pata in LEGS:
        b = next((x for x in huesos if x['name'] == pata), None)
        if b is None or 'rotation' in b or not b.get('cubes'):
            continue
        cubo = max(b['cubes'], key=lambda c: c['size'][1])
        alto = cubo['size'][1]
        if alto < MIN:
            continue
        # Corte a la mitad (entero, para que la UV caiga en una fila): arriba la mitad redondeada hacia arriba
        hu = int(alto / 2 + 0.5)
        y_corte = cubo['origin'][1] + alto - hu
        rodilla = [b['pivot'][0], num(y_corte), b['pivot'][2]]
        # La pata y las capas que cuelgan de ella con su mismo nombre
        for capa in [b] + [x for x in huesos if x.get('parent') == pata and x['name'].endswith('_' + pata)]:
            arriba, abajo = [], []
            for c in capa.get('cubes', []):
                partes = cortar(c, y_corte) if 'uv' in c and isinstance(c['uv'], list) else None
                if partes is None:
                    (abajo if c['origin'][1] + c['size'][1] <= y_corte else arriba).append(c)
                else:
                    arriba.append(partes[0])
                    abajo.append(partes[1])
            capa['cubes'] = arriba
            nombre = capa['name'] + '_lower'
            padre = pata + '_lower' if capa is not b else pata
            if abajo:
                nuevos.append({'name': nombre, 'parent': padre, 'pivot': rodilla, 'cubes': abajo})
            elif capa is b:
                nuevos.append({'name': nombre, 'parent': padre, 'pivot': rodilla})
        hechas += 1
    # Los tramos de abajo de la pata antes que los de sus capas (el padre tiene que existir antes)
    nuevos.sort(key=lambda n: n['parent'].endswith('_lower'))
    huesos.extend(nuevos)
    with open(ruta, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(geo, f, indent='\t')
        f.write('\n')
    return '%d patas' % hechas


def sin_rotula(ruta):
    """Quita el cubo de rotula (1 pixel de alto, justo encima de la rodilla) de los tramos de abajo."""
    with open(ruta, encoding='utf-8') as f:
        geo = json.load(f)
    quitados = 0
    for b in geo['minecraft:geometry'][0]['bones']:
        if not b['name'].endswith('_lower') or not b.get('cubes'):
            continue
        y = b['pivot'][1]
        antes = len(b['cubes'])
        # La rotula: 1 pixel justo encima de la rodilla, sobre un cubo del tramo que acaba en ella
        tramo = any(abs(c['origin'][1] + c['size'][1] - y) < 1e-3 for c in b['cubes'])
        b['cubes'] = [c for c in b['cubes'] if not (tramo and abs(c['origin'][1] - y) < 1e-3 and c['size'][1] == 1)]
        quitados += antes - len(b['cubes'])
    if quitados:
        with open(ruta, 'w', encoding='utf-8', newline='\n') as f:
            json.dump(geo, f, indent='\t')
            f.write('\n')
    return quitados


def main():
    for f in sorted(os.listdir(DIR)):
        if f.endswith('.geo.json'):
            ruta = os.path.join(DIR, f)
            print(f, rodillas(ruta), '- rotulas quitadas:', sin_rotula(ruta))


if __name__ == '__main__':
    main()
