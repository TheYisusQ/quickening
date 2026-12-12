"""Mandibula de los modelos animados (0.31.0): separa la parte de abajo del hocico en su propio hueso.

Uso: python quickening-wildlife/tools/bocas.py   (despues de rodillas.py; si el modelo ya tiene
"jaw", no hace nada)

Para cada modelo de BOCAS, cada cubo de la lista se parte en tres:
- arriba: todo el cubo menos las filas de abajo (jh pixeles);
- abajo-atras: las filas de abajo detras de la mandibula (si la mandibula no ocupa todo el fondo);
- la mandibula: las filas de abajo de los jd pixeles de delante, en el hueso nuevo "jaw" (hijo del
  hueso del cubo, con el pivote en la bisagra: arriba y atras de la mandibula).
Las caras de fuera conservan los pixeles de Minecraft (box UV pasado a UV por cara, recortado), asi
que con la boca cerrada el modelo se ve igual. Las caras nuevas de dentro (paladar, lengua y el fondo
de la boca) toman dos muestras de color de una zona libre de la textura (BOCA: x, y), que pinta
AnimalTextureEdit (Recipe.mouth): lengua en (x, y) y fondo oscuro en (x + 2, y), de 2x2.

Box UV de GeckoLib (GeometryQuadUvs.ofBoxUv), cubo w x h x d en (u, v):
  east (u, v+d, d, h), north (u+d, v+d, w, h), west (u+d+w, v+d, d, h), south (u+2d+w, v+d, w, h),
  up (u+d, v, w, d), down (u+d+w, v+d, w, -d).
Dentro de cada cara, la u y la v avanzan como en el despliegue de la caja (ver EJES).
"""
import json
import os

DIR = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'quickening_wildlife',
                   'geckolib', 'models', 'entity')

# modelo: (hueso, [(indice del cubo, filas de la mandibula jh, fondo jd)], zona de la boca (x, y))
BOCAS = {
    'cow': ('head', [(0, 2, 4), (1, 2, 1)], (60, 62)),
    'cow_baby': ('head', [(0, 1, 3), (3, 1, 1)], (60, 62)),
    'sheep': ('head', [(0, 2, 4)], (60, 62)),
    'sheep_baby': ('head', [(0, 1, 3)], (60, 62)),
    'pig': ('head', [(0, 1, 4)], (60, 62)),
    'pig_cold': ('head', [(0, 1, 4)], (60, 62)),
    'pig_baby': ('head', [(0, 1, 3)], (60, 62)),
    'goat': ('nose', [(0, 2, 4)], (56, 0)),
    'goat_baby': ('head', [(0, 1, 3)], (60, 62)),
    'horse': ('upper_mouth', [(0, 2, 5)], (56, 0)),
    'donkey': ('upper_mouth', [(0, 2, 5)], (56, 0)),
    'mule': ('upper_mouth', [(0, 2, 5)], (56, 0)),
    'horse_baby': ('skull', [(0, 1, 4)], (60, 62)),
    'donkey_baby': ('head_r1', [(0, 1, 4)], (60, 62)),
    'mule_baby': ('head_r1', [(0, 1, 4)], (60, 62)),
    'llama': ('head', [(0, 1, 4)], (124, 62)),
    'llama_baby': ('head', [(1, 1, 3)], (60, 62)),
    'camel': ('head', [(2, 2, 6)], (124, 126)),
    'camel_baby': ('head', [(2, 1, 3)], (60, 62)),
}

# Por cara: (eje de la u, la u crece hacia el maximo del eje?, eje de la v, la v crece hacia el maximo?)
# Ejes 0 x, 1 y, 2 z. En las caras de lado la v crece hacia abajo.
EJES = {
    'north': (0, False, 1, False),
    'south': (0, True, 1, False),
    'east': (2, False, 1, False),
    'west': (2, True, 1, False),
    'up': (0, False, 2, False),
    'down': (0, False, 2, False),
}


def num(v):
    v = round(float(v), 4)
    return int(v) if v == int(v) else v


def caras_box(u, v, w, h, d):
    return {
        'east': ([u, v + d], [d, h]), 'north': ([u + d, v + d], [w, h]), 'west': ([u + d + w, v + d], [d, h]),
        'south': ([u + 2 * d + w, v + d], [w, h]), 'up': ([u + d, v], [w, d]), 'down': ([u + d + w, v + d], [w, -d]),
    }


def sub_cara(cara, uv, size, lo, hi, sub_lo, sub_hi):
    """Recorta la cara (uv, size del cubo entero de lo a hi) al sub-cubo sub_lo..sub_hi."""
    au, su, av, sv = EJES[cara]

    def t(eje, crece, a, b):
        n = hi[eje] - lo[eje]
        f = lambda c: (c - lo[eje]) / n if crece else (hi[eje] - c) / n
        t0, t1 = sorted((f(a), f(b)))
        return t0, t1
    tu0, tu1 = t(au, su, sub_lo[au], sub_hi[au])
    tv0, tv1 = t(av, sv, sub_lo[av], sub_hi[av])
    return {'uv': [num(uv[0] + tu0 * size[0]), num(uv[1] + tv0 * size[1])],
            'uv_size': [num((tu1 - tu0) * size[0]), num((tv1 - tv0) * size[1])]}


def pieza(cubo, sub_lo, sub_hi, dentro):
    """Sub-cubo con UV por cara; las caras de 'dentro' ({cara: (uv, size)}) van a la muestra de la boca."""
    lo = cubo['origin']
    hi = [lo[i] + cubo['size'][i] for i in range(3)]
    u, v = cubo['uv']
    w, h, d = cubo['size']
    box = caras_box(u, v, w, h, d)
    uv = {}
    for cara, (c_uv, c_size) in box.items():
        if cara in dentro:
            uv[cara] = {'uv': list(dentro[cara][0]), 'uv_size': list(dentro[cara][1])}
        else:
            uv[cara] = sub_cara(cara, c_uv, c_size, lo, hi, sub_lo, sub_hi)
    out = {'origin': [num(c) for c in sub_lo], 'size': [num(sub_hi[i] - sub_lo[i]) for i in range(3)], 'uv': uv}
    for k in ('inflate', 'mirror'):
        if k in cubo:
            out[k] = cubo[k]
    return out


def boca(ruta, hueso, cortes, zona):
    with open(ruta, encoding='utf-8') as f:
        geo = json.load(f)
    huesos = geo['minecraft:geometry'][0]['bones']
    if any(b['name'] == 'jaw' for b in huesos):
        return 'ya tiene'
    b = next(x for x in huesos if x['name'] == hueso)
    lengua = (zona, (2, 2))
    fondo = ((zona[0] + 2, zona[1]), (2, 2))
    quedan, mandibula = [], []
    bisagra_y, bisagra_z = None, None
    for i, c in enumerate(b['cubes']):
        corte = next((k for k in cortes if k[0] == i), None)
        if corte is None:
            quedan.append(c)
            continue
        _, jh, jd = corte
        lo = c['origin']
        hi = [lo[k] + c['size'][k] for k in range(3)]
        yc, zc = lo[1] + jh, lo[2] + jd
        # Arriba: el paladar (cara de abajo) es de dentro de la boca
        quedan.append(pieza(c, [lo[0], yc, lo[2]], hi, {'down': fondo}))
        # Abajo-atras: su cara de delante es el fondo de la boca
        if zc < hi[2] - 1e-6:
            quedan.append(pieza(c, lo, [hi[0], yc, hi[2]], {'north': fondo, 'up': fondo}))
        # Mandibula: lengua arriba, fondo detras
        mandibula.append(pieza(c, lo, [hi[0], yc, zc], {'up': lengua, 'south': fondo}))
        bisagra_y = yc if bisagra_y is None else bisagra_y
        bisagra_z = zc if bisagra_z is None else max(bisagra_z, zc)
    b['cubes'] = quedan
    jaw = {'name': 'jaw', 'parent': hueso, 'pivot': [num(b['pivot'][0]), num(bisagra_y), num(bisagra_z)], 'cubes': mandibula}
    # Justo despues de su padre
    huesos.insert(huesos.index(b) + 1, jaw)
    with open(ruta, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(geo, f, indent='\t')
        f.write('\n')
    return 'boca en %s, bisagra y=%s z=%s' % (hueso, num(bisagra_y), num(bisagra_z))


def main():
    for modelo, (hueso, cortes, zona) in BOCAS.items():
        print(modelo, boca(os.path.join(DIR, modelo + '.geo.json'), hueso, cortes, zona))


if __name__ == '__main__':
    main()
