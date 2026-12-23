"""Pivote del cuello en la cruz (0.39.0).

Uso: python quickening-wildlife/tools/cuellos.py   (despues de rodillas.py y bocas.py; si el hueso ya
tiene el pivote nuevo, no hace nada)

El hueso del cuello (head) de los caballos y las llamas giraba desde un punto bajo, en el pecho: al
mirar a los lados o arriba y abajo, la base del cuello se salia del cuerpo y el giro no parecia de
un cuello. El pivote pasa a la cruz: arriba, donde el cuello se une a la columna, sobre los hombros.

Si el hueso tiene una rotacion de reposo (el cuello inclinado del caballo), cambiar el pivote movera
la cabeza en reposo; se compensa desplazando todo lo que cuelga del hueso (cubos, pivotes de los
cubos y huesos hijos) en d = (Pn - Po) - R^-1 (Pn - Po), asi que en reposo el modelo se ve igual.

Rotacion x de Bedrock (grados positivos: la punta de arriba va hacia delante, -z):
  dy' = dy cos(a) + dz sin(a),  dz' = -dy sin(a) + dz cos(a)
"""
import json
import math
import os

DIR = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'quickening_wildlife',
                   'geckolib', 'models', 'entity')

# modelo: pivote nuevo del hueso head (pixeles del modelo), en la cruz
CUELLOS = {
    'horse': [0, 21, -8], 'donkey': [0, 21, -8], 'mule': [0, 21, -8],
    'horse_baby': [0, 15, -5],
    'llama': [0, 21, -7], 'llama_baby': [0, 12.5, -5],
    'camel': [0, 29, -12], 'camel_baby': [0, 18.5, -8.5],
    # Cuello corto: donde la cabeza se une al cuerpo, a la altura del lomo
    'cow': [0, 21.5, -8], 'cow_baby': [0, 11.5, -5.2],
    'pig': [0, 13, -6], 'pig_cold': [0, 13, -6], 'pig_baby': [0, 7, -3],
}
# Sin cambios: la cria de burro y de mula (su cuello ya gira desde el lomo), la cabra (pivote ya
# arriba, en el borde del cuerpo) y la oveja (pivote a la altura del lomo).


def num(v):
    v = round(float(v), 4)
    return int(v) if v == int(v) else v


def rot_inv(a, dy, dz):
    """R^-1 de la rotacion x de Bedrock (a en grados)."""
    c, s = math.cos(math.radians(a)), math.sin(math.radians(a))
    return dy * c - dz * s, dy * s + dz * c


def subarbol(huesos, raiz):
    nombres = {raiz}
    cambio = True
    while cambio:
        cambio = False
        for b in huesos:
            if b.get('parent') in nombres and b['name'] not in nombres:
                nombres.add(b['name'])
                cambio = True
    return [b for b in huesos if b['name'] in nombres]


def cuello(ruta, nuevo):
    with open(ruta, encoding='utf-8') as f:
        geo = json.load(f)
    huesos = geo['minecraft:geometry'][0]['bones']
    head = next(b for b in huesos if b['name'] == 'head')
    po = head['pivot']
    if [num(v) for v in po] == [num(v) for v in nuevo]:
        return 'ya tiene'
    a = (head.get('rotation') or [0, 0, 0])[0]
    dy, dz = nuevo[1] - po[1], nuevo[2] - po[2]
    iy, iz = rot_inv(a, dy, dz)
    d = [nuevo[0] - po[0], dy - iy, dz - iz]
    for b in subarbol(huesos, 'head'):
        if b is not head:
            b['pivot'] = [num(b['pivot'][k] + d[k]) for k in range(3)]
        for c in b.get('cubes', []):
            c['origin'] = [num(c['origin'][k] + d[k]) for k in range(3)]
            if 'pivot' in c:
                c['pivot'] = [num(c['pivot'][k] + d[k]) for k in range(3)]
    head['pivot'] = [num(v) for v in nuevo]
    with open(ruta, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(geo, f, indent='\t')
        f.write('\n')
    return 'pivote %s -> %s (compensado %s)' % (po, head['pivot'], [num(v) for v in d])


def main():
    for modelo, nuevo in CUELLOS.items():
        ruta = os.path.join(DIR, modelo + '.geo.json')
        if nuevo is None:
            print(modelo, 'sin cambios (ver nota)')
            continue
        print(modelo, cuello(ruta, nuevo))


if __name__ == '__main__':
    main()
