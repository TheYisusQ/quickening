"""Escribe los geo.json de GeckoLib de los animales de la tanda 2 de animaciones (cabra, caballo, burro,
mula, llama y camello; adultos y crias) a partir de la geometria de Minecraft 26.3, con las piezas
nuevas de cada especie (orejas con el pivote en la raiz, parpados, pupilas, colas en tramos...).

Uso: python quickening-wildlife/tools/geo_vanilla.py <capas.json>
<capas.json> sale de arte/herramientas/VolcarModelos.java (las LayerDefinition del juego en JSON). No va
al repositorio; los geo.json que salen de el si van en el mod, como los demas modelos.

Paso de Minecraft a geo (el mismo que bbmodel_a_geo.py): pivote y cubos en coordenadas absolutas del
modelo sin girar, (x, 24 - y, z); giros en grados con el mismo signo que en Java. Un hueso hijo tiene
el pivote en el del padre mas su desplazamiento (sin girar: GeckoLib aplica los giros en cadena).
La escala de la raiz (burro 0.87, mula 0.92) no se copia: la pone el renderizador.

Las piezas nuevas se escriben ya en coordenadas geo. Las texturas de las piezas nuevas (parpado, pupila,
cola de la cabra...) las compone el mod (AnimalTextureEdit) en zonas libres de cada textura.
"""
import json
import math
import os
import sys

DIR = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'quickening_wildlife',
                   'geckolib', 'models', 'entity')


def num(v):
    v = round(float(v), 4)
    return int(v) if v == int(v) else v


def vec(v):
    return [num(x) for x in v]


# --- Carga -------------------------------------------------------------------------------------------

def cargar(capas, clave):
    """Huesos geo (lista, padres antes que hijos) de la capa <clave> del volcado."""
    huesos = []

    def walk(nodo, padre, abs_padre):
        pose = nodo['pose']
        abs_ = [abs_padre[i] + pose[i] for i in range(3)]
        b = {'name': nodo['name'], 'pivot': vec([abs_[0], 24 - abs_[1], abs_[2]]), 'cubes': []}
        if padre:
            b['parent'] = padre
        rot = [math.degrees(pose[3 + i]) for i in range(3)]
        if any(abs(x) > 1e-4 for x in rot):
            b['rotation'] = vec(rot)
        for c in nodo.get('cubes', []):
            x, y, z = c['o']
            w, h, d = c['d']
            cube = {'origin': vec([abs_[0] + x, 24 - (abs_[1] + y + h), abs_[2] + z]), 'size': vec([w, h, d]),
                    'uv': vec(c['uv'])}
            if c['g'][0]:
                cube['inflate'] = num(c['g'][0])
            if c['m']:
                cube['mirror'] = True
            b['cubes'].append(cube)
        huesos.append(b)
        for hijo in nodo.get('children', []):
            walk(hijo, nodo['name'], abs_)

    for hijo in capas[clave]['root'].get('children', []):
        walk(hijo, None, [0, 0, 0])
    return huesos


# --- Herramientas -------------------------------------------------------------------------------------

def hueso(bs, nombre):
    for b in bs:
        if b['name'] == nombre:
            return b
    raise KeyError(nombre)


def renombrar(bs, viejo, nuevo):
    for b in bs:
        if b['name'] == viejo:
            b['name'] = nuevo
        if b.get('parent') == viejo:
            b['parent'] = nuevo


def nuevo(bs, nombre, padre, pivote, cubos=(), rot=None, despues=None):
    b = {'name': nombre, 'pivot': vec(pivote), 'cubes': list(cubos)}
    if padre:
        b['parent'] = padre
    if rot and any(rot):
        b['rotation'] = vec(rot)
    i = len(bs) if despues is None else bs.index(hueso(bs, despues)) + 1
    bs.insert(i, b)
    return b


def sacar_cubo(bs, de, indice, nombre, pivote, rot=None):
    """Pasa un cubo de <de> a un hueso nuevo, hijo de <de> (las coordenadas no cambian)."""
    cubo = hueso(bs, de)['cubes'].pop(indice)
    return nuevo(bs, nombre, de, pivote, [cubo], rot, despues=de)


def a_raiz(bs, nombre):
    """Saca un hueso a la raiz (solo si ningun antecesor esta girado: las coordenadas no cambian)."""
    b = hueso(bs, nombre)
    p = b.get('parent')
    while p:
        assert 'rotation' not in hueso(bs, p), (nombre, p)
        p = hueso(bs, p).get('parent')
    b.pop('parent', None)


def trocear(bs, nombre, cortes, nombres):
    """Parte el unico cubo de <nombre> a lo largo (hacia abajo en Y, sin girar) en tramos encadenados:
    cortes = altos de cada tramo desde arriba. El primero se queda con el nombre y el giro; los demas
    son hijos del anterior con el pivote en su borde de arriba. La UV sigue en box UV: cada tramo
    toma las filas que le tocan (v + lo ya cortado); la tapa de abajo de la punta repite pelo del lado."""
    b = hueso(bs, nombre)
    assert len(b['cubes']) == 1, nombre
    c = b['cubes'][0]
    ox, oy, oz = c['origin']
    w, h, d = c['size']
    assert abs(sum(cortes) - h) < 1e-6, (nombre, cortes, h)
    tope = oy + h
    hechos = 0
    padre = nombre
    piv = b['pivot']
    for i, (alto, n) in enumerate(zip(cortes, nombres)):
        cubo = dict(c)
        cubo['origin'] = vec([ox, tope - hechos - alto, oz])
        cubo['size'] = vec([w, alto, d])
        cubo['uv'] = vec([c['uv'][0], c['uv'][1] + hechos])
        if i == 0:
            b['cubes'] = [cubo]
        else:
            pivote = [piv[0], tope - hechos, piv[2]] if i else piv
            nuevo(bs, n, padre, pivote, [cubo], despues=padre)
            padre = n
        hechos += alto


def centrar_patas(bs, y=None):
    """Pivote de cada pata (sin girar) en el centro de su cubo en X y Z (Minecraft lo pone en una
    esquina en algunos modelos): asi la pata gira sobre si misma y el pie queda donde se mide."""
    for n in ('right_front_leg', 'left_front_leg', 'right_hind_leg', 'left_hind_leg'):
        b = hueso(bs, n)
        assert 'rotation' not in b, n
        c = b['cubes'][0]
        b['pivot'] = vec([c['origin'][0] + c['size'][0] / 2, b['pivot'][1] if y is None else y,
                          c['origin'][2] + c['size'][2] / 2])


def plano(u, v, w, h, lado):
    """UV por cara de un parpado o una pupila (todas las caras con el mismo dibujo de w x h pixeles
    desde (u, v)); <lado>: 'north' (mira al frente) o 'x' (mira a un lado)."""
    ancho = {'north': w, 'x': w}[lado]
    caras = {}
    for k in ('north', 'south', 'east', 'west'):
        caras[k] = {'uv': [u, v], 'uv_size': [ancho if (k in ('north', 'south')) == (lado == 'north') else 1, h]}
    for k in ('up', 'down'):
        caras[k] = {'uv': [u + ancho, v + 1], 'uv_size': [-ancho, -1]}
    return caras


def ojo_lado(bs, padre, lado, x, y_arriba, z0, z1, uv_parpado, uv_pupila=None, alto=1.0):
    """Parpado (y pupila) en una cara lateral: x = cara del ojo (la del lado del animal), y_arriba = borde
    de arriba del ojo, z0..z1 = largo del ojo. El parpado mide 1 pixel con el pivote en su borde de
    arriba (el renderizador lo estira); la pupila, 1 pixel en el borde de detras del ojo."""
    s = -1 if lado == 'right' else 1
    zc = (z0 + z1) / 2
    # Pegados a la cara (como en la vaca): parpado de 0.2 y pupila de 0.1 de grueso hacia fuera
    nuevo(bs, lado + '_eyelid', padre, [x + s * 0.1, y_arriba, zc], [{
        'origin': vec([x if s > 0 else x - 0.2, y_arriba - 1, z0]), 'size': vec([0.2, 1, z1 - z0]),
        'uv': plano(uv_parpado[0], uv_parpado[1], round(z1 - z0), 1, 'x')}])
    if uv_pupila:
        nuevo(bs, lado + '_pupil', padre, [x + s * 0.05, y_arriba - alto / 2, z1 - 0.5], [{
            'origin': vec([x if s > 0 else x - 0.1, y_arriba - alto, z1 - 1]), 'size': vec([0.1, alto, 1]),
            'uv': plano(uv_pupila[0], uv_pupila[1], 1, 1, 'x')}])


def ojo_frente(bs, padre, lado, x0, x1, y_arriba, z, uv_parpado, uv_pupila=None):
    """Parpado (y pupila) en la cara de delante, como los de la vaca: ojo de x0..x1 con el borde de
    arriba en y_arriba sobre la cara z. La pupila, de 1 pixel, en la esquina de abajo y de fuera."""
    w = x1 - x0
    nuevo(bs, lado + '_eyelid', padre, [(x0 + x1) / 2, y_arriba, z - 0.1], [{
        'origin': vec([x0, y_arriba - 1, z - 0.2]), 'size': vec([w, 1, 0.2]),
        'uv': plano(uv_parpado[0], uv_parpado[1], round(w), 1, 'north')}])
    if uv_pupila:
        xp = x0 if lado == 'right' else x1 - 1
        nuevo(bs, lado + '_pupil', padre, [xp + 0.5, y_arriba - 1.5, z - 0.05], [{
            'origin': vec([xp, y_arriba - 2, z - 0.1]), 'size': [1, 1, 0.1],
            'uv': plano(uv_pupila[0], uv_pupila[1], 1, 1, 'north')}])


def cola_nueva(bs, raiz, tramos):
    """Cola que Minecraft no tiene, colgando del cuerpo por un hueso sin cubos (tail_root) que deshace
    el giro del cuerpo (como colas.py): los tramos se escriben en el espacio del modelo sin girar.
    tramos: [(nombre, pivote, [(origen, tamano, uv)], rot)] en cadena."""
    cuerpo = hueso(bs, 'body')
    rx = (cuerpo.get('rotation') or [0, 0, 0])[0]
    a = math.radians(rx)
    py, pz = cuerpo['pivot'][1], cuerpo['pivot'][2]
    dy, dz = raiz[1] - py, raiz[2] - pz
    c, s_ = math.cos(a), math.sin(a)
    pr = [raiz[0], py + dy * c - dz * s_, pz + dy * s_ + dz * c]
    off = [pr[i] - raiz[i] for i in range(3)]
    nuevo(bs, 'tail_root', 'body', pr, rot=[-rx, 0, 0] if rx else None)['_nuevo'] = True
    padre = 'tail_root'
    for nombre, piv, cubos, rot in tramos:
        b = nuevo(bs, nombre, padre, [piv[i] + off[i] for i in range(3)],
                  [{'origin': vec([o[i] + off[i] for i in range(3)]), 'size': vec(t), 'uv': list(uv)} for o, t, uv in cubos], rot)
        b['_nuevo'] = True
        padre = nombre


# --- Modelos ------------------------------------------------------------------------------------------

def cabra(capas):
    bs = cargar(capas, 'goat')
    # La cabeza de Minecraft gira sobre un punto en mitad del cuerpo: pasa al cuello.
    hueso(bs, 'head')['pivot'] = [0.5, 17, -7]
    centrar_patas(bs)
    # Orejas: en Minecraft son cubos de la cabeza; pasan a huesos con el pivote en la raiz.
    sacar_cubo(bs, 'head', 0, 'right_ear', [-2, 20, -9.5])
    sacar_cubo(bs, 'head', 0, 'left_ear', [3, 20, -9.5])
    # Ojo: 1x2 (negro sobre blanco) en los lados del hocico (hueso nose, girado 55 grados). Solo parpado:
    # con un pixel de ancho no hay pupila que mover.
    ojo_lado(bs, 'nose', 'right', -2, 20, -10, -9, (52, 22))
    ojo_lado(bs, 'nose', 'left', 3, 20, -10, -9, (52, 22))
    # Cola corta y levantada (Minecraft no la tiene): arriba en la grupa, inclinada hacia atras.
    nuevo(bs, 'tail', 'body', [0.5, 16.5, 9.5], [{'origin': [-0.5, 16, 9], 'size': [2, 3, 1], 'uv': [52, 17]}],
          rot=[-25, 0, 0])
    return bs, 64, 64


def cabra_cria(capas):
    bs = cargar(capas, 'goat_baby')
    # HeadMain repite el cubo de la cabeza: fuera.
    bs.remove(hueso(bs, 'HeadMain'))
    ojo_lado(bs, 'head', 'right', -2, 11.31, -5.15, -4.15, (40, 40))
    ojo_lado(bs, 'head', 'left', 2, 11.31, -5.15, -4.15, (40, 40))
    nuevo(bs, 'tail', 'body', [0, 8.7, 4.5], [{'origin': [-0.5, 8.2, 4], 'size': [1, 2, 1], 'uv': [44, 40]}],
          rot=[-25, 0, 0])
    return bs, 64, 64


# --- Caballos ------------------------------------------------------------------------------------------

RENOMBRE_CABALLO = {'head_parts': 'head', 'head': 'skull'}


def renombres(bs, mapa):
    # De una vez (head -> skull y head_parts -> head se pisarian)
    for b in bs:
        b['name'] = mapa.get(b['name'], b['name'])
        if 'parent' in b:
            b['parent'] = mapa.get(b['parent'], b['parent'])


def envolver(bs, nombre, raiz):
    """Hueso girado con el pivote fuera de su raiz (orejas de la cria de caballo): pasa a llamarse
    <nombre>_shape (con su giro y su cubo) y cuelga de un hueso nuevo <nombre>, sin giro, con el
    pivote en la raiz. Asi lo procedural gira desde la raiz y la pose de reposo no cambia."""
    b = hueso(bs, nombre)
    b['name'] = nombre + '_shape'
    padre = b.pop('parent', None)
    w = nuevo(bs, nombre, padre, raiz, despues=None)
    bs.remove(w)
    bs.insert(bs.index(b), w)
    b['parent'] = nombre


def capa_extra(bs, capas, clave, prefijo, base_clave, mapa):
    """Huesos de una capa de equipo que no estan en el modelo (montura: silla, bridas...), con
    prefijo, colgando del hueso que toque del modelo."""
    base = {b['name'] for b in cargar(capas, base_clave)}
    for b in cargar(capas, clave):
        if b['name'] in base:
            continue
        b['name'] = prefijo + b['name']
        b['parent'] = mapa.get(b['parent'], b['parent'])
        b['_nuevo'] = True
        bs.append(b)


def capa_copia(bs, prefijo, inflar, solo=None):
    """Copia, con prefijo e inflada, de los cubos de Minecraft del modelo (no de las piezas nuevas):
    la armadura del caballo, la alfombra de la llama. Cada copia cuelga del hueso que copia."""
    for b in list(bs):
        if not b['cubes'] or b.get('_nuevo') or (solo and b['name'] not in solo):
            continue
        cubos = []
        for c in b['cubes']:
            c = dict(c)
            c['inflate'] = num(c.get('inflate', 0) + inflar)
            cubos.append(c)
        n = nuevo(bs, prefijo + b['name'], b['name'], b['pivot'], cubos)
        n['_nuevo'] = True


def marcar(bs, *nombres):
    for n in nombres:
        hueso(bs, n)['_nuevo'] = True


def equino(capas, clave, silla, armadura):
    """Caballo, burro y mula adultos (AbstractEquineModel): head_parts (cuello) pasa a head, que es el
    hueso que mira y el que bajan los clips; la cabeza de verdad queda como skull."""
    bs = cargar(capas, clave)
    renombres(bs, RENOMBRE_CABALLO)
    if clave == 'horse':
        # Orejas: en Minecraft giran desde el pivote de la cabeza; pasan a su raiz.
        hueso(bs, 'right_ear')['pivot'] = [-1.55, 30, -7.5]
        hueso(bs, 'left_ear')['pivot'] = [1.55, 30, -7.5]
    # Crin en dos tramos, colgando del borde de atras del cuello (gira de lado, en Y)
    hueso(bs, 'mane')['pivot'] = [0, 31, -7]
    trocear(bs, 'mane', [8, 8], ['mane', 'mane2'])
    # Cola en tres tramos (cuelga girada 30 grados hacia atras, como en Minecraft)
    trocear(bs, 'tail', [5, 5, 4], ['tail', 'tail2', 'tail3'])
    centrar_patas(bs)
    # Ojo de 2x1 en los lados de la cabeza (blanco detras, negro delante): parpado y pupila
    ojo_lado(bs, 'skull', 'right', -3, 30, -12, -10, (0, 0), (4, 0))
    ojo_lado(bs, 'skull', 'left', 3, 30, -12, -10, (0, 0), (4, 0))
    marcar(bs, 'right_eyelid', 'left_eyelid', 'right_pupil', 'left_pupil')
    capa_extra(bs, capas, silla, 'saddle_', clave, RENOMBRE_CABALLO)
    if armadura:
        capa_copia(bs, 'armor_', 0.1)
    return bs, 64, 64


def caballo_cria(capas):
    bs = cargar(capas, 'horse_baby')
    renombres(bs, RENOMBRE_CABALLO)
    # Orejas con el pivote en medio y giradas: un hueso sin giro en la raiz las lleva
    envolver(bs, 'right_ear', [-2, 23.8, -4.65])
    envolver(bs, 'left_ear', [2, 23.8, -4.35])
    ojo_lado(bs, 'skull', 'right', -3, 23, -8, -6, (32, 13), (35, 13))
    ojo_lado(bs, 'skull', 'left', 3, 23, -8, -6, (32, 13), (35, 13))
    return bs, 64, 64


def burro_cria(capas):
    """Cria de burro (y de mula: BabyDonkeyModel). Las patas cuelgan del cuerpo: pasan a la raiz."""
    bs = cargar(capas, 'donkey_baby')
    renombres(bs, RENOMBRE_CABALLO)
    for n in ('right_front_leg', 'left_front_leg', 'right_hind_leg', 'left_hind_leg'):
        a_raiz(bs, n)
    # Ojo de un pixel: solo parpado, en el cubo girado de la cabeza (head_r1)
    ojo_lado(bs, 'head_r1', 'right', -3, 21.6, -10.4, -9.4, (50, 13))
    ojo_lado(bs, 'head_r1', 'left', 3, 21.6, -10.4, -9.4, (50, 13))
    return bs, 64, 64


# --- Llamas -------------------------------------------------------------------------------------------

def llama(capas):
    """Llama y llama ambulante adultas (LlamaModel: la cabeza es un solo hueso con cuello, hocico y
    orejas; el cuerpo, girado 90 grados como el de la vaca)."""
    bs = cargar(capas, 'llama')
    sacar_cubo(bs, 'head', 2, 'right_ear', [-2.5, 33, -9])
    sacar_cubo(bs, 'head', 2, 'left_ear', [2.5, 33, -9])
    centrar_patas(bs)
    # Ojo de 2x2, marron con la pupila pintada: solo parpado (una pupila 3D no cabe en 2 pixeles)
    ojo_frente(bs, 'head', 'right', -3, -1, 32, -12, (80, 0))
    ojo_frente(bs, 'head', 'left', 1, 3, 32, -12, (80, 0))
    marcar(bs, 'right_eyelid', 'left_eyelid')
    # Cola corta (no esta en Minecraft), colgando de la grupa como la de la vaca
    cola_nueva(bs, (0, 21, 10), [('tail', (0, 21, 10.5), [((-1, 18, 10), (2, 3, 1), (84, 0))], (15, 0, 0))])
    # Alfombra o adornos de la llama ambulante: el modelo entero inflado 0.5 (LLAMA_DECOR)
    capa_copia(bs, 'decor_', 0.5)
    return bs, 128, 64


def llama_cria(capas):
    bs = cargar(capas, 'llama_baby')
    sacar_cubo(bs, 'head', 2, 'left_ear', [1.5, 21, -6])
    sacar_cubo(bs, 'head', 2, 'right_ear', [-1.5, 21, -6])
    ojo_frente(bs, 'head', 'right', -2, -1, 20, -8, (32, 0))
    ojo_frente(bs, 'head', 'left', 1, 2, 20, -8, (32, 0))
    marcar(bs, 'right_eyelid', 'left_eyelid')
    nuevo(bs, 'tail', 'body', [0, 12.5, 6.5], [{'origin': [-0.5, 10.5, 6.5], 'size': [1, 2, 1], 'uv': [36, 0]}],
          rot=[15, 0, 0])['_nuevo'] = True
    capa_copia(bs, 'decor_', 0.2)
    return bs, 64, 64


# --- Camellos -----------------------------------------------------------------------------------------

def camello(capas):
    """Camello adulto (AdultCamelModel). El ojo es una raya de un pixel que dobla la esquina de la
    cabeza (dos pixeles en el lado y uno delante): el parpado lleva las dos caras. La cola de Minecraft
    es un plano: se queda plano, en dos tramos para que tenga inercia."""
    bs = cargar(capas, 'camel')
    centrar_patas(bs)
    # La cabeza a la raiz, como en los demas animales: los clips la mueven aparte del cuerpo
    a_raiz(bs, 'head')
    hueso(bs, 'right_ear')['pivot'] = [-3.5, 43, -19.5]
    hueso(bs, 'left_ear')['pivot'] = [3.5, 43, -19.5]
    for lado, x, xf in (('right', -3.5, -3.5), ('left', 3.5, 2.5)):
        ojo_lado(bs, 'head', lado, x, 43, -25, -23, (16, 0))
        hueso(bs, lado + '_eyelid')['cubes'].append({
            'origin': vec([xf, 42, -25.2]), 'size': [1, 1, 0.2], 'uv': plano(18, 0, 1, 1, 'north')})
    marcar(bs, 'right_eyelid', 'left_eyelid')
    trocear(bs, 'tail', [7, 7], ['tail', 'tail2'])
    capa_extra(bs, capas, 'camel_saddle', 'saddle_', 'camel', {})
    return bs, 128, 128


def camello_cria(capas):
    bs = cargar(capas, 'camel_baby')
    centrar_patas(bs)
    a_raiz(bs, 'head')
    ojo_lado(bs, 'head', 'right', -2.5, 27, -15, -13, (16, 0))
    ojo_lado(bs, 'head', 'left', 2.5, 27, -15, -13, (16, 0))
    marcar(bs, 'right_eyelid', 'left_eyelid')
    trocear(bs, 'tail', [5, 4], ['tail', 'tail2'])
    return bs, 64, 64


MODELOS = {
    'camel': camello,
    'camel_baby': camello_cria,
    'llama': llama,
    'llama_baby': llama_cria,
    'goat': cabra,
    'goat_baby': cabra_cria,
    'horse': lambda c: equino(c, 'horse', 'horse_saddle', True),
    'horse_baby': caballo_cria,
    'donkey': lambda c: equino(c, 'donkey', 'donkey_saddle', False),
    'donkey_baby': burro_cria,
    # La mula es el burro con otra textura y otra escala (y su cria, la del burro)
    'mule': lambda c: equino(c, 'mule', 'donkey_saddle', False),
    'mule_baby': burro_cria,
}


def escribir(nombre, bs, tw, th):
    for b in bs:
        b.pop('_nuevo', None)
        if not b['cubes']:
            del b['cubes']
    geo = {
        'format_version': '1.12.0',
        'minecraft:geometry': [{
            'description': {
                'identifier': 'geometry.' + nombre, 'texture_width': tw, 'texture_height': th,
                'visible_bounds_width': 4, 'visible_bounds_height': 3.5, 'visible_bounds_offset': [0, 1.25, 0],
            },
            'bones': bs,
        }],
    }
    with open(os.path.join(DIR, nombre + '.geo.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump(geo, f, indent='\t')
        f.write('\n')
    print('ok:', nombre, len(bs), 'huesos')


def main(ruta, *solo):
    with open(ruta, encoding='utf-8') as f:
        capas = json.load(f)
    for nombre, hacer in MODELOS.items():
        if solo and nombre not in solo:
            continue
        escribir(nombre, *hacer(capas))


if __name__ == '__main__':
    main(*sys.argv[1:])
