"""Pone las colas 3D en los modelos de la vaca, la oveja y el cerdo (adultos y crias), que en Minecraft
no la tienen modelada: la vaca ni pintada (cola fina y larga, en tres tramos con la borla oscura), la
oveja tampoco (corta, con su lana encima) y el cerdo pintada en la textura (enroscada, en tres tramos).

Uso: python quickening-wildlife/tools/colas.py
Se ejecuta despues de bbmodel_a_geo.py (que no las conoce): quita las colas que hubiera y las vuelve a
poner. La textura de cada tramo la compone el mod (AnimalTextureEdit, cajas desde (20,40)).

Los tramos van en cadena (tail -> tail2 -> tail3), con el pivote en la raiz, colgando de un hueso sin
cubos (tail_root) que es hijo del cuerpo: asi la cola sigue al cuerpo en todo (respiracion, bote al
andar, tumbarse). En los adultos el cuerpo esta girado 90 grados en X; tail_root lo deshace (-90) para
que los tramos se escriban y se muevan en el espacio del modelo. Las coordenadas de abajo son las del
modelo sin girar (pixeles, Y arriba, Z positiva hacia atras).
"""
import json
import math
import os

DIR = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'quickening_wildlife',
                   'geckolib', 'models', 'entity')


def tramo(nombre, pivote, cubos, rot=None, lana=None):
    """cubos: [(origen, tamano, uv)]; lana: inflado de la copia de lana (wool_<nombre>), o None."""
    return {'nombre': nombre, 'pivote': pivote, 'cubos': cubos, 'rot': rot, 'lana': lana}


# modelo: (raiz de la cola en el modelo, [tramos en cadena])
COLAS = {
    'cow': ((0, 21.5, 10), [
        tramo('tail', (0, 21.5, 10.5), [((-0.5, 17.5, 10), (1, 4, 1), (20, 40))], rot=(6, 0, 0)),
        tramo('tail2', (0, 17.5, 10.5), [((-0.5, 13.5, 10), (1, 4, 1), (24, 40))]),
        tramo('tail3', (0, 13.5, 10.5), [((-0.5, 10.5, 10), (1, 3, 1), (28, 40)), ((-1, 7.5, 9.5), (2, 3, 2), (32, 40))]),
    ]),
    'cow_baby': ((0, 11.5, 6), [
        tramo('tail', (0, 11.5, 6.5), [((-0.5, 8.5, 6), (1, 3, 1), (20, 40))], rot=(6, 0, 0)),
        tramo('tail2', (0, 8.5, 6.5), [((-0.5, 5.5, 6), (1, 3, 1), (24, 40)), ((-1, 3.5, 5.5), (2, 2, 2), (28, 40))]),
    ]),
    'sheep': ((0, 16.5, 9.5), [
        tramo('tail', (0, 16.5, 10), [((-1, 13.5, 9.5), (2, 3, 1), (20, 40))], rot=(8, 0, 0), lana=0.5),
    ]),
    'sheep_baby': ((0, 8.5, 5), [
        tramo('tail', (0, 8.5, 5.5), [((-0.5, 6.5, 5), (1, 2, 1), (20, 40))], rot=(8, 0, 0), lana=0.4),
    ]),
    # Enroscada: hacia atras, arriba y hacia delante (la espiral pintada de Minecraft)
    'pig': ((0, 12.5, 8), [
        tramo('tail', (0, 12.5, 8), [((-0.5, 12, 8), (1, 1, 2), (20, 40))]),
        tramo('tail2', (0, 12.5, 9.5), [((-0.5, 12.5, 9.5), (1, 2, 1), (26, 40))]),
        tramo('tail3', (0, 14, 10), [((-0.5, 14.5, 9), (1, 1, 1), (30, 40))]),
    ]),
    'pig_baby': ((0, 7, 5), [
        tramo('tail', (0, 7, 5), [((-0.5, 6.5, 5), (1, 1, 1), (20, 40))]),
        tramo('tail2', (0, 7, 5.5), [((-0.5, 7.5, 5.5), (1, 1, 1), (24, 40))]),
    ]),
}
COLAS['pig_cold'] = COLAS['pig']


def num(v):
    v = round(float(v), 4)
    return int(v) if v == int(v) else v


def inversa(pivote_cuerpo, rot_x, punto):
    """Punto del modelo -> el mismo punto antes del giro del cuerpo (rot_x grados en X, convenio Bedrock)."""
    a = -math.radians(rot_x)
    dy, dz = punto[1] - pivote_cuerpo[1], punto[2] - pivote_cuerpo[2]
    # Giro directo: (dy, dz) -> (dy cos a - dz sin a, dy sin a + dz cos a); el inverso usa -a
    c, s = math.cos(-a), math.sin(-a)
    return (punto[0], pivote_cuerpo[1] + dy * c - dz * s, pivote_cuerpo[2] + dy * s + dz * c)


def poner(modelo, raiz, tramos):
    ruta = os.path.join(DIR, modelo + '.geo.json')
    with open(ruta, encoding='utf-8') as f:
        geo = json.load(f)
    huesos = geo['minecraft:geometry'][0]['bones']
    huesos[:] = [b for b in huesos if not (b['name'].startswith('tail') or b['name'].startswith('wool_tail'))]
    cuerpo = next(b for b in huesos if b['name'] == 'body')
    rx = (cuerpo.get('rotation') or [0, 0, 0])[0]
    # tail_root: pivote en la raiz, llevado al espacio del cuerpo sin girar, con el giro deshecho
    pr = inversa(cuerpo['pivot'], rx, raiz)
    off = [pr[i] - raiz[i] for i in range(3)]
    root = {'name': 'tail_root', 'parent': 'body', 'pivot': [num(v) for v in pr]}
    if rx:
        root['rotation'] = [num(-rx), 0, 0]
    nuevos = [root]
    padre = 'tail_root'
    for t in tramos:
        b = {'name': t['nombre'], 'parent': padre, 'pivot': [num(t['pivote'][i] + off[i]) for i in range(3)]}
        if t['rot']:
            b['rotation'] = [num(v) for v in t['rot']]
        b['cubes'] = [{'origin': [num(o[i] + off[i]) for i in range(3)], 'size': [num(v) for v in s], 'uv': list(uv)}
                      for o, s, uv in t['cubos']]
        nuevos.append(b)
        if t['lana'] is not None:
            w = {'name': 'wool_' + t['nombre'], 'parent': t['nombre'], 'pivot': b['pivot'],
                 'cubes': [dict(c, inflate=t['lana']) for c in b['cubes']]}
            nuevos.append(w)
        padre = t['nombre']
    huesos.extend(nuevos)
    with open(ruta, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(geo, f, indent='\t')
        f.write('\n')
    print('ok:', modelo, ', '.join(b['name'] for b in nuevos))


def main():
    for modelo, (raiz, tramos) in COLAS.items():
        poner(modelo, raiz, tramos)


if __name__ == '__main__':
    main()
