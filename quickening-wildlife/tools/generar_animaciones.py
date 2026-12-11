"""Escribe los clips de los animales animados (GeckoLib, formato de animacion de Bedrock 1.8.0):
vaca, oveja y cerdo, adultos y crias.

Uso: python quickening-wildlife/tools/generar_animaciones.py
Salida: quickening-wildlife/src/main/resources/assets/quickening_wildlife/geckolib/animations/entity/
<modelo>.animation.json para cada modelo de MODELOS.

Los clips se escriben en "pixeles de vaca" (patas de 12) y cada modelo los recibe con las posiciones
a escala de sus patas (ESCALA: el cerdo, patas de 6, a la mitad; las crias, a la de las suyas); los
angulos no cambian. Lo que cambia de una especie a otra: cuanto baja al tumbarse, como pasta (la vaca
arranca la hierba con la cabeza baja; la oveja, como la de Minecraft, baja la cabeza 9 pixeles y da
tirones cortos; el cerdo hoza: empuja con el hocico y lo levanta) y como bebe.

Los ciclos de las patas se muestrean de una funcion (apoyo lento y vuelo rapido con la pata
levantada); el resto son poses clave escritas a mano.

Convenio de los valores (el de Blockbench/Bedrock; GeckoLib invierte x e y al cargar):
- rotacion x positiva: la cabeza baja el hocico; la pata lleva el pie hacia ATRAS.
- rotacion y positiva: gira hacia la derecha de la vaca. z positiva: inclina a la izquierda.
- posicion: y hacia arriba, z positiva hacia atras, en pixeles del modelo.
Huesos: head (hijos right_ear, left_ear, ...), body (girado 90 en el modelo), right_front_leg,
left_front_leg, right_hind_leg, left_hind_leg.
"""
import json
import math
import os

DIR = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'quickening_wildlife',
                   'geckolib', 'animations', 'entity')

# modelo: (especie, escala de las posiciones = patas / 12)
MODELOS = {
    'cow': ('vaca', 1.0), 'cow_baby': ('vaca', 0.5),
    'sheep': ('oveja', 1.0), 'sheep_baby': ('oveja', 5 / 12),
    'pig': ('cerdo', 0.5), 'pig_baby': ('cerdo', 2 / 12),
    'goat': ('cabra', 10 / 12), 'goat_baby': ('cabra', 5 / 12),
    'horse': ('caballo', 11 / 12), 'horse_baby': ('caballo', 9 / 12),
    'donkey': ('caballo', 11 / 12), 'donkey_baby': ('caballo', 8 / 12),
    'mule': ('caballo', 11 / 12), 'mule_baby': ('caballo', 8 / 12),
    'llama': ('llama', 14 / 12), 'llama_baby': ('llama', 7.5 / 12),
    'camel': ('camello', 21 / 12), 'camel_baby': ('camello', 12.5 / 12),
}
# Cuanto baja todo al tumbarse (pixeles de vaca): el cuerpo queda a 1-3 pixeles del suelo
BAJADA = {'vaca': -9.0, 'oveja': -10.0, 'cerdo': -10.0, 'cabra': -8.0, 'caballo': -11.0, 'llama': -13.0, 'camello': -11.0}

LEGS = ['right_front_leg', 'left_front_leg', 'right_hind_leg', 'left_hind_leg']
ALL_ROOT = ['head', 'body'] + LEGS


def r(v):
    v = round(v, 3)
    return 0 if v == 0 else v


def key(t):
    return '%.4g' % round(t, 4)


def channel(frames):
    """frames: lista de (t, [x, y, z]) -> dict de keyframes"""
    return {key(t): [r(c) for c in v] for t, v in frames}


def leg_cycle(length, phases, duty, amp, lift, steps=16):
    """Ciclo de patas: en apoyo el pie va de delante (+amp) a detras (-amp) despacio; en vuelo vuelve
    deprisa y levantado. Devuelve {hueso: {"rotation":..., "position":...}}."""
    bones = {}
    for bone, phase in phases.items():
        rot, pos = [], []
        for i in range(steps + 1):
            t = length * i / steps
            u = (i / steps + phase) % 1.0
            if u < duty:
                s = u / duty
                a = amp * math.cos(math.pi * s)          # +amp -> -amp
                y = 0.0
            else:
                s = (u - duty) / (1 - duty)
                a = -amp * math.cos(math.pi * s)         # -amp -> +amp
                y = lift * math.sin(math.pi * s)
            # Pie hacia delante = rotacion x negativa en el convenio de Bedrock
            rot.append((t, [-a, 0, 0]))
            pos.append((t, [0, y, 0]))
        bones[bone] = {'rotation': channel(rot), 'position': channel(pos)}
    return bones


def wave(length, f, steps=16):
    return [(length * i / steps, f(i / steps)) for i in range(steps + 1)]


def merge(bones, bone, ch, frames):
    bones.setdefault(bone, {})[ch] = channel(frames)


def gait(length, phases, duty, amp, lift, bob, head_nod, body_pitch=0.0, body_roll=0.0, bob_per_cycle=2):
    b = leg_cycle(length, phases, duty, amp, lift)
    w = 2 * math.pi * bob_per_cycle
    merge(b, 'body', 'position', wave(length, lambda u: [0, -bob * (0.5 - 0.5 * math.cos(w * u)), 0]))
    merge(b, 'head', 'position', wave(length, lambda u: [0, -bob * (0.5 - 0.5 * math.cos(w * u + 0.6)), 0]))
    merge(b, 'head', 'rotation', wave(length, lambda u: [head_nod * math.sin(w * u + 0.6), 0, 0]))
    if body_pitch or body_roll:
        merge(b, 'body', 'rotation', wave(length, lambda u: [body_pitch * math.sin(2 * math.pi * u),
                                                             0, body_roll * math.sin(2 * math.pi * u)]))
    return b


def static(pose, length, loop=True):
    """pose: {hueso: {canal: [x,y,z]}} -> clip quieto"""
    bones = {}
    for bone, chans in pose.items():
        for ch, v in chans.items():
            merge(bones, bone, ch, [(0, v), (length, v)])
    return {'loop': loop, 'animation_length': length, 'bones': bones}


def keyed(length, tracks, loop=False):
    """tracks: {hueso: {canal: [(t, [x,y,z]), ...]}}"""
    bones = {}
    for bone, chans in tracks.items():
        for ch, frames in chans.items():
            merge(bones, bone, ch, frames)
    return {'loop': loop, 'animation_length': length, 'bones': bones}


# --- Poses de tumbada -------------------------------------------------------------------------
def lie_pose(down):
    return {
        'body': {'position': [0, down, 0]},
        'head': {'position': [0, down, 0], 'rotation': [8, 0, 0]},
        'right_front_leg': {'position': [0, down, 0], 'rotation': [90, 0, 0]},
        'left_front_leg': {'position': [0, down, 0], 'rotation': [90, 0, 0]},
        'right_hind_leg': {'position': [0, down, 0], 'rotation': [-90, 0, -8]},
        'left_hind_leg': {'position': [0, down, 0], 'rotation': [-90, 0, 8]},
    }


STAND = {b: {'position': [0, 0, 0], 'rotation': [0, 0, 0]} for b in ALL_ROOT}


def lerp_pose(a, b, s):
    out = {}
    for bone in ALL_ROOT:
        out[bone] = {}
        for ch in ('position', 'rotation'):
            va = a.get(bone, {}).get(ch, [0, 0, 0])
            vb = b.get(bone, {}).get(ch, [0, 0, 0])
            out[bone][ch] = [va[i] + (vb[i] - va[i]) * s for i in range(3)]
    return out


def poses_to_tracks(frames):
    """frames: [(t, pose)] -> tracks"""
    tracks = {}
    for t, pose in frames:
        for bone, chans in pose.items():
            for ch, v in chans.items():
                tracks.setdefault(bone, {}).setdefault(ch, []).append((t, v))
    return tracks


def with_(pose, **changes):
    """Copia de pose cambiando huesos: with_(p, head={'rotation': [...]})"""
    out = {b: dict(c) for b, c in pose.items()}
    for bone, chans in changes.items():
        out.setdefault(bone, {}).update(chans)
    return out


def pastar_vaca():
    """Pastar: cabeza al suelo, mordiscos y, de vez en cuando, un paso adelante."""
    L = 3.2
    gz = {'head': {'rotation': [], 'position': []}}
    for t, x, z in [(0, 58, 0), (0.35, 64, 3), (0.5, 57, -2), (0.9, 60, 0), (1.2, 65, -3), (1.35, 57, 2),
                    (1.9, 59, 0), (2.3, 63, 2), (2.45, 57, 0), (3.2, 58, 0)]:
        gz['head']['rotation'].append((t, [x, 0, z]))
    for t, y, zz in [(0, -9, -1.5), (1.6, -9.3, -1.5), (2.5, -9, -2.5), (3.2, -9, -1.5)]:
        gz['head']['position'].append((t, [0, y, zz]))
    gz['body'] = {'rotation': [(0, [2, 0, 0]), (3.2, [2, 0, 0])], 'position': [(0, [0, -0.3, 0]), (3.2, [0, -0.3, 0])]}
    gz['right_front_leg'] = {'rotation': [(0, [0, 0, 0]), (2.2, [0, 0, 0]), (2.45, [-18, 0, 0]), (2.7, [-6, 0, 0]), (3.2, [0, 0, 0])],
                             'position': [(0, [0, 0, 0]), (2.2, [0, 0, 0]), (2.35, [0, 1, 0]), (2.6, [0, 0, 0]), (3.2, [0, 0, 0])]}
    return keyed(L, gz, loop=True)


def pastar_oveja():
    """Pastar de la oveja, desde el comer hierba de Minecraft: la cabeza baja 9 pixeles con unos 36
    grados y da tirones cortos (arranca la hierba: el hocico sube y vuelve), en tandas con pausas,
    y de vez en cuando un paso adelante."""
    L = 4.0
    rot, pos = [(0, [38, 0, 0])], [(0, [0, -9, -1])]
    # tandas de tirones: (inicio, numero)
    for t0, n in [(0.3, 3), (1.9, 4)]:
        for i in range(n):
            t = t0 + i * 0.28
            lado = 3 if i % 2 else -3
            rot += [(t, [46, 0, lado]), (t + 0.1, [30, 0, -lado * 0.5]), (t + 0.22, [38, 0, 0])]
        pos += [(t0, [0, -9.4, -1]), (t0 + n * 0.28, [0, -9, -1])]
    rot.append((L, [38, 0, 0]))
    pos.append((L, [0, -9, -1]))
    gz = {'head': {'rotation': rot, 'position': pos}}
    gz['body'] = {'rotation': [(0, [2, 0, 0]), (L, [2, 0, 0])], 'position': [(0, [0, -0.3, 0]), (L, [0, -0.3, 0])]}
    gz['left_front_leg'] = {'rotation': [(0, [0, 0, 0]), (3.2, [0, 0, 0]), (3.45, [-18, 0, 0]), (3.7, [-6, 0, 0]), (L, [0, 0, 0])],
                            'position': [(0, [0, 0, 0]), (3.2, [0, 0, 0]), (3.35, [0, 1, 0]), (3.6, [0, 0, 0]), (L, [0, 0, 0])]}
    return keyed(L, gz, loop=True)


def hozar_cerdo():
    """Hozar: el hocico al suelo empuja hacia delante (la cabeza baja y avanza), levanta tierra con un
    golpe hacia arriba y de lado, y vuelve; a veces da un paso para seguir."""
    L = 3.0
    rot = [(0, [42, 0, 0])]
    pos = [(0, [0, -8, -1])]
    for t0, lado in [(0.2, 1), (0.95, -1), (1.7, 1)]:
        rot += [(t0, [50, 4 * lado, 0]), (t0 + 0.25, [52, 6 * lado, 2 * lado]), (t0 + 0.38, [28, -4 * lado, -5 * lado]),
                (t0 + 0.6, [42, 0, 0])]
        pos += [(t0, [0, -8.6, -2.5]), (t0 + 0.25, [0, -8.8, -3.5]), (t0 + 0.38, [0, -7.2, -1.5]), (t0 + 0.6, [0, -8, -1])]
    rot.append((L, [42, 0, 0]))
    pos.append((L, [0, -8, -1]))
    gz = {'head': {'rotation': rot, 'position': pos}}
    gz['body'] = {'rotation': [(0, [3, 0, 0]), (0.45, [4, 0, 0]), (1.2, [4, 0, 0]), (1.95, [4, 0, 0]), (L, [3, 0, 0])],
                  'position': [(0, [0, -0.3, 0]), (0.45, [0, -0.3, -1]), (0.6, [0, -0.3, 0]), (L, [0, -0.3, 0])]}
    gz['right_front_leg'] = {'rotation': [(0, [0, 0, 0]), (2.4, [0, 0, 0]), (2.6, [-20, 0, 0]), (2.8, [-6, 0, 0]), (L, [0, 0, 0])],
                             'position': [(0, [0, 0, 0]), (2.4, [0, 0, 0]), (2.5, [0, 1.5, 0]), (2.7, [0, 0, 0]), (L, [0, 0, 0])]}
    return keyed(L, gz, loop=True)


def pastar_caballo():
    """Pastar del caballo: el cuello (hueso head) baja hasta el suelo, arranca con los labios (cabeceos
    cortos y de lado) y avanza un paso de vez en cuando."""
    L = 3.6
    rot = [(0, [68, 0, 0])]
    for t, x, z in [(0.4, 72, 3), (0.55, 65, -2), (1.0, 69, 0), (1.5, 73, -3), (1.65, 66, 2), (2.2, 68, 0),
                    (2.6, 72, 2), (2.75, 66, 0)]:
        rot.append((t, [x, 0, z]))
    rot.append((L, [68, 0, 0]))
    gz = {'head': {'rotation': rot, 'position': [(0, [0, -2, -1]), (L, [0, -2, -1])]}}
    gz['body'] = {'rotation': [(0, [2, 0, 0]), (L, [2, 0, 0])], 'position': [(0, [0, -0.3, 0]), (L, [0, -0.3, 0])]}
    gz['right_front_leg'] = {'rotation': [(0, [0, 0, 0]), (2.9, [0, 0, 0]), (3.1, [-16, 0, 0]), (3.3, [-5, 0, 0]), (L, [0, 0, 0])],
                             'position': [(0, [0, 0, 0]), (2.9, [0, 0, 0]), (3.0, [0, 1, 0]), (3.25, [0, 0, 0]), (L, [0, 0, 0])]}
    return keyed(L, gz, loop=True)


def encabritarse():
    """Encabritado (caballos): el modelo entero gira sobre las patas de atras (lo pone el renderizador);
    aqui, las de delante encogidas y pataleando, las de atras derechas contra el giro y el cuello alto."""
    L = 0.8
    tr = {
        'right_front_leg': {'rotation': [(0, [-55, 0, 0]), (0.2, [-30, 0, 0]), (0.4, [-55, 0, 0]), (0.6, [-35, 0, 0]), (L, [-55, 0, 0])]},
        'left_front_leg': {'rotation': [(0, [-35, 0, 0]), (0.2, [-58, 0, 0]), (0.4, [-35, 0, 0]), (0.6, [-55, 0, 0]), (L, [-35, 0, 0])]},
        'right_hind_leg': {'rotation': [(0, [40, 0, 0]), (L, [40, 0, 0])]},
        'left_hind_leg': {'rotation': [(0, [40, 0, 0]), (L, [40, 0, 0])]},
        'head': {'rotation': [(0, [-20, 0, 0]), (0.4, [-26, 0, 4]), (L, [-20, 0, 0])]},
    }
    return keyed(L, tr, loop=True)


def construir(especie):
    anims = {}
    DOWN = BAJADA[especie]
    LIE = lie_pose(DOWN)
    if especie == 'camello':
        # Sentado, el camello lleva el cuello alto
        LIE['head'] = {'position': [0, DOWN, 0], 'rotation': [-6, 0, 0]}

    # Quieta: el peso pasa muy despacio de una pata a otra.
    L = 6.0
    idle = {}
    merge(idle, 'body', 'rotation', wave(L, lambda u: [0, 0, 0.5 * math.sin(2 * math.pi * u)], 12))
    merge(idle, 'body', 'position', wave(L, lambda u: [0.1 * math.sin(2 * math.pi * u), 0, 0], 12))
    # Sin balanceo de cabeza: hacia donde mira lo decide la capa procedural (fijaciones).
    merge(idle, 'right_hind_leg', 'rotation', wave(L, lambda u: [0, 0, -0.5 * math.sin(2 * math.pi * u)], 12))
    merge(idle, 'left_hind_leg', 'rotation', wave(L, lambda u: [0, 0, -0.5 * math.sin(2 * math.pi * u)], 12))
    anims['idle'] = {'loop': True, 'animation_length': L, 'bones': idle}

    # Paso: secuencia lateral (las patas del mismo lado casi a la vez), apoyo largo.
    anims['walk'] = {'loop': True, 'animation_length': 1.0, 'bones': gait(
        1.0, {'left_hind_leg': 0.0, 'left_front_leg': 0.85, 'right_hind_leg': 0.5, 'right_front_leg': 0.35},
        duty=0.68, amp=33, lift=1.2, bob=0.35, head_nod=3, body_roll=1.5)}
    # Trote: diagonales a la vez.
    anims['trot'] = {'loop': True, 'animation_length': 0.7, 'bones': gait(
        0.7, {'left_front_leg': 0.0, 'right_hind_leg': 0.0, 'right_front_leg': 0.5, 'left_hind_leg': 0.5},
        duty=0.5, amp=40, lift=1.8, bob=0.7, head_nod=4)}
    # Galope: las de atras empujan juntas y el cuerpo cabecea una vez por ciclo.
    anims['gallop'] = {'loop': True, 'animation_length': 0.55, 'bones': gait(
        0.55, {'left_hind_leg': 0.0, 'right_hind_leg': 0.08, 'left_front_leg': 0.5, 'right_front_leg': 0.58},
        duty=0.38, amp=50, lift=2.5, bob=1.2, head_nod=8, body_pitch=6, bob_per_cycle=1)}

    if especie in ('oveja', 'cabra'):
        # La cabra arranca la hierba a tirones, como la oveja
        anims['graze'] = pastar_oveja()
    elif especie == 'cerdo':
        anims['root'] = hozar_cerdo()
    elif especie in ('llama', 'camello'):
        # Las llamas de Minecraft no pastan; si alguna vez lo hacen, bajan el cuello como el caballo
        anims['graze'] = pastar_caballo()
    elif especie == 'caballo':
        anims['graze'] = pastar_caballo()
        anims['rear'] = encabritarse()
    else:
        anims['graze'] = pastar_vaca()

    # Rumiar (aditivo, solo cabeza): el modelo no tiene mandibula, asi que solo un cabeceo minimo al
    # cerrar la boca. Nada de vaiven lateral: se lee como una cabeza que tiembla.
    L = 1.2
    ch = {}
    merge(ch, 'head', 'rotation', wave(L, lambda u: [0.5 * max(0.0, math.sin(4 * math.pi * u)), 0, 0], 12))
    anims['chew'] = {'loop': True, 'animation_length': L, 'bones': ch}

    # Beber: cabeza baja y lengüetazos rapidos.
    L = 2.0
    dr = {}
    # Los caballos llegan al agua con el cuello (que es su hueso head)
    baja, pos = {'caballo': (66, [0, -2, -1]), 'llama': (80, [0, -1, -2])}.get(especie, (48, [0, -8, -2]))
    merge(dr, 'head', 'rotation', wave(L, lambda u: [baja + 4 * max(0.0, math.sin(8 * math.pi * u)), 0, 0], 16))
    merge(dr, 'head', 'position', [(0, pos), (L, pos)])
    merge(dr, 'body', 'rotation', [(0, [3, 0, 0]), (L, [3, 0, 0])])
    merge(dr, 'right_front_leg', 'rotation', [(0, [-6, 0, 0]), (L, [-6, 0, 0])])
    merge(dr, 'left_front_leg', 'rotation', [(0, [-6, 0, 0]), (L, [-6, 0, 0])])
    anims['drink'] = {'loop': True, 'animation_length': L, 'bones': dr}

    # Tumbarse: primero se arrodilla delante, luego baja detras.
    kneel = with_(STAND,
                  body={'position': [0, -4.5, 0], 'rotation': [14, 0, 0]},
                  head={'position': [0, -6, 0], 'rotation': [10, 0, 0]},
                  right_front_leg={'position': [0, -6, 0], 'rotation': [90, 0, 0]},
                  left_front_leg={'position': [0, -6, 0], 'rotation': [90, 0, 0]})
    anims['lie_down'] = keyed(2.0, poses_to_tracks([(0, STAND), (0.8, kneel), (1.0, kneel), (1.7, lerp_pose(LIE, kneel, 0.05)), (2.0, LIE)]))
    anims['lie'] = static(LIE, 4.0)
    # Cabeza quieta: a donde mira lo decide la capa procedural.
    merge(anims['lie']['bones'], 'head', 'rotation', [(0, [8, 0, 0]), (4.0, [8, 0, 0])])
    # Levantarse: primero detras (como las vacas de verdad), luego delante.
    rump_up = with_(LIE,
                    body={'position': [0, -5, 0], 'rotation': [16, 0, 0]},
                    head={'position': [0, -7, 0], 'rotation': [4, 0, 0]},
                    right_hind_leg={'position': [0, -2, 0], 'rotation': [0, 0, 0]},
                    left_hind_leg={'position': [0, -2, 0], 'rotation': [0, 0, 0]})
    anims['get_up'] = keyed(1.6, poses_to_tracks([(0, LIE), (0.7, rump_up), (0.85, rump_up), (1.6, STAND)]))

    # Dormir: tumbada con la cabeza apoyada de lado.
    if especie == 'camello':
        # El camello dormita sentado con el cuello alto: solo cabecea un poco
        sleep = with_(LIE, head={'position': [0, DOWN - 1, 0], 'rotation': [12, 15, -4]})
    else:
        sleep = with_(LIE, head={'position': [0, DOWN - 2.5, 1.5], 'rotation': [22, 55, -12]})
    anims['sleep'] = static(sleep, 5.0)

    # Alerta: cabeza alta y quieta (los vistazos los pone la capa procedural, por fijaciones).
    L = 3.0
    al = {}
    merge(al, 'head', 'rotation', [(0, [-14, 0, 0]), (L, [-14, 0, 0])])
    merge(al, 'head', 'position', [(0, [0, 1, -0.5]), (L, [0, 1, -0.5])])
    merge(al, 'body', 'rotation', [(0, [-2, 0, 0]), (L, [-2, 0, 0])])
    anims['alert'] = {'loop': True, 'animation_length': L, 'bones': al}

    # Respingo: un brinco corto con la cabeza hacia arriba.
    st = {}
    up = [(0, [0, 0, 0]), (0.12, [0, 1.8, 0]), (0.3, [0, 0.4, 0]), (0.5, [0, 0, 0]), (0.8, [0, 0, 0])]
    for b in ALL_ROOT:
        merge(st, b, 'position', up)
    merge(st, 'head', 'rotation', [(0, [0, 0, 0]), (0.1, [-25, 0, 0]), (0.45, [-15, 0, 0]), (0.8, [0, 0, 0])])
    merge(st, 'body', 'rotation', [(0, [0, 0, 0]), (0.12, [-6, 0, 3]), (0.4, [-2, 0, 0]), (0.8, [0, 0, 0])])
    for b, a in [('right_front_leg', -25), ('left_front_leg', -25), ('right_hind_leg', 10), ('left_hind_leg', 10)]:
        merge(st, b, 'rotation', [(0, [0, 0, 0]), (0.12, [a, 0, 0]), (0.45, [0, 0, 0]), (0.8, [0, 0, 0])])
    anims['startle'] = {'loop': False, 'animation_length': 0.8, 'bones': st}

    # Sacudirse (al salir del agua): cuerpo y cabeza de lado a lado, cada vez menos.
    L = 1.2
    sh = {}
    merge(sh, 'body', 'rotation', wave(L, lambda u: [0, 0, 11 * math.sin(2 * math.pi * 4.5 * u) * (1 - u)], 36))
    merge(sh, 'head', 'rotation', wave(L, lambda u: [0, -10 * math.sin(2 * math.pi * 4.5 * u + 0.5) * (1 - u), -16 * math.sin(2 * math.pi * 4.5 * u + 0.5) * (1 - u)], 36))
    merge(sh, 'right_ear', 'rotation', wave(L, lambda u: [0, 0, 30 * abs(math.sin(2 * math.pi * 4.5 * u + 0.9)) * (1 - u)], 36))
    merge(sh, 'left_ear', 'rotation', wave(L, lambda u: [0, 0, -30 * abs(math.sin(2 * math.pi * 4.5 * u + 0.9)) * (1 - u)], 36))
    anims['shake'] = {'loop': False, 'animation_length': L, 'bones': sh}

    # Gestos aditivos: mover una oreja.
    for name, bone, sign in [('ear_flick', 'right_ear', 1), ('ear_flick_left', 'left_ear', -1)]:
        anims[name] = {'loop': False, 'animation_length': 0.4, 'bones': {bone: {'rotation': channel(
            [(0, [0, 0, 0]), (0.07, [-10, 0, 38 * sign]), (0.16, [4, 0, -8 * sign]), (0.26, [0, 0, 6 * sign]), (0.4, [0, 0, 0])])}}}

    return anims


def main():
    for modelo, (especie, k) in MODELOS.items():
        anims = construir(especie)
        escribir(os.path.join(DIR, modelo + '.animation.json'), anims if k == 1 else escalar(anims, k))
        print('ok:', modelo, ', '.join(anims))


def escalar(anims, k):
    """Copia de los clips con todas las posiciones multiplicadas por k."""
    out = json.loads(json.dumps(anims))
    for a in out.values():
        for canales in a['bones'].values():
            pos = canales.get('position')
            if pos is None:
                continue
            if isinstance(pos, list):
                canales['position'] = [r(v * k) for v in pos]
            else:
                canales['position'] = {t: [r(v * k) for v in xyz] for t, xyz in pos.items()}
    return out


def escribir(ruta, anims):
    data = {'format_version': '1.8.0', 'animations': anims}
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    with open(ruta, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(data, f, indent=1)
        f.write('\n')


if __name__ == '__main__':
    main()
