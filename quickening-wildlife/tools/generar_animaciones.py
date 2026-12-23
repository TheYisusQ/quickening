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

# Especies cuyo modelo tiene mandibula (tools/bocas.py). En la 0.35.0 solo quedo el camello (en las
# demas la boca abierta quedaba rara); en la 0.39.0 vuelve, rediseñada, a caballos, llamas y cabra.
CON_BOCA = {'camello', 'caballo', 'llama', 'cabra'}
# Apertura maxima de sus clips (grados): (abrir, de lado). El camello abre como hasta ahora; los demas
# solo entreabren (labios) y la cabra casi no abre: mueve la mandibula de lado. Al escupir o con su
# sonido abren lo que diga su perfil (quickening/animation/<modelo>.json, "jaw").
TOPE_BOCA = {'caballo': (12, 3), 'llama': (10, 6), 'cabra': (3, 6)}

LEGS = ['right_front_leg', 'left_front_leg', 'right_hind_leg', 'left_hind_leg']
KNEES = [l + '_lower' for l in LEGS]
ALL_ROOT = ['head', 'body'] + LEGS + KNEES


def r(v):
    v = round(v, 3)
    return 0 if v == 0 else v


def key(t):
    return '%.4g' % round(t, 4)


def channel(frames):
    """frames: lista de (t, [x, y, z]) -> dict de keyframes"""
    return {key(t): [r(c) for c in v] for t, v in frames}


# Rodillas (0.31.0): cada pata tiene un tramo de abajo <pata>_lower. Rotacion x positiva del tramo de
# abajo = pie hacia atras: el carpo (delante) se dobla en positivo y el corvejon (detras) en negativo.
def knee_name(bone):
    return bone + '_lower'


def knee_sign(bone):
    return 1 if 'front' in bone else -1


def leg_cycle(length, phases, duty, amp, lift, steps=16, knee=(60, 45)):
    """Ciclo de patas: en apoyo el pie va de delante (+amp) a detras (-amp) despacio con la pata recta;
    en vuelo vuelve deprisa y levantado doblando la rodilla (knee: grados del carpo y del corvejon en
    mitad del vuelo). Devuelve {hueso: {"rotation":..., "position":...}}."""
    bones = {}
    for bone, phase in phases.items():
        rot, pos, kn = [], [], []
        flex = knee[0] if 'front' in bone else knee[1]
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
                # La rodilla hace casi todo el levantar: el pie solo sube un poco de la cadera
                y = 0.35 * lift * math.sin(math.pi * s)
            # La rodilla se dobla al despegar y se estira antes de apoyar (pico al 40 % del vuelo)
            k = 0.0
            if u >= duty:
                s = (u - duty) / (1 - duty)
                k = flex * math.sin(math.pi * min(1.0, s / 0.8)) if s < 0.8 else 0.0
            # Pie hacia delante = rotacion x negativa en el convenio de Bedrock
            rot.append((t, [-a, 0, 0]))
            pos.append((t, [0, y, 0]))
            kn.append((t, [knee_sign(bone) * k, 0, 0]))
        bones[bone] = {'rotation': channel(rot), 'position': channel(pos)}
        bones[knee_name(bone)] = {'rotation': channel(kn)}
    return bones


def wave(length, f, steps=16):
    return [(length * i / steps, f(i / steps)) for i in range(steps + 1)]


def merge(bones, bone, ch, frames):
    bones.setdefault(bone, {})[ch] = channel(frames)


def gait(length, phases, duty, amp, lift, bob, head_nod, body_pitch=0.0, body_roll=0.0, bob_per_cycle=2, knee=(60, 45)):
    b = leg_cycle(length, phases, duty, amp, lift, knee=knee)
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
    """Tumbada con las patas plegadas: delante el antebrazo hacia delante y la cana doblada hacia atras
    por debajo (el carpo adelante); detras el muslo hacia atras y la cana doblada hacia delante por
    debajo de la barriga (el corvejon atras)."""
    return {
        'body': {'position': [0, down, 0]},
        'head': {'position': [0, down, 0], 'rotation': [8, 0, 0]},
        'right_front_leg': {'position': [0, down, 0], 'rotation': [-40, 0, 0]},
        'left_front_leg': {'position': [0, down, 0], 'rotation': [-40, 0, 0]},
        'right_front_leg_lower': {'rotation': [140, 0, 0]},
        'left_front_leg_lower': {'rotation': [140, 0, 0]},
        'right_hind_leg': {'position': [0, down, 0], 'rotation': [42, 0, -10]},
        'left_hind_leg': {'position': [0, down, 0], 'rotation': [42, 0, 10]},
        'right_hind_leg_lower': {'rotation': [-135, 0, 0]},
        'left_hind_leg_lower': {'rotation': [-135, 0, 0]},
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


# --- Mandibula (0.31.0) --------------------------------------------------------------------------
# Hueso "jaw" (tools/bocas.py): rotacion x positiva abre la boca (baja la punta), y la mueve de lado.
def mascar(t0, t1, periodo=0.42, abre=7.0, lado=3.0):
    """Masticar de t0 a t1: abre y cierra con un poco de vaiven lateral."""
    out = []
    n = max(1, int((t1 - t0) / periodo))
    for i in range(n):
        t = t0 + i * periodo
        s = 1 if i % 2 == 0 else -1
        out += [(t, [0, 0, 0]), (t + periodo * 0.45, [abre, lado * s, 0])]
    out.append((t0 + n * periodo, [0, 0, 0]))
    return out


def bocado(t, abre=20.0, antes=0.22):
    """Un bocado: abre antes de llegar a la hierba y cierra de golpe al arrancarla (en t)."""
    return [(t - antes, [0, 0, 0]), (t - 0.06, [abre, 0, 0]), (t + 0.04, [0, 0, 0])]


def pista_mandibula(L, pasos):
    """pasos: lista de keyframes (t, [x, y, z]) ya ordenados -> pista con principio y fin cerrados."""
    out = [(0, [0, 0, 0])]
    for t, v in pasos:
        if 0 < t < L and t > out[-1][0] + 1e-3:
            out.append((t, v))
    out.append((L, [0, 0, 0]))
    return out


def pastar_vaca():
    """Pastar: cabeza al suelo, abre la boca, arranca la hierba de un tiron y la mastica un par de
    segundos (con la cabeza algo mas alta) antes del siguiente bocado; a veces da un paso."""
    L = 4.0
    gz = {'head': {'rotation': [], 'position': []}}
    for t, x, z in [(0, 60, 0), (0.3, 66, 2), (0.42, 54, -3), (0.6, 56, 0), (1.4, 55, 1), (2.2, 56, -1),
                    (3.0, 55, 0), (3.5, 60, 0), (4.0, 60, 0)]:
        gz['head']['rotation'].append((t, [x, 0, z]))
    for t, y, zz in [(0, -9, -1.5), (0.3, -9.4, -2), (0.5, -8.6, -1.5), (3.2, -8.6, -1.5), (4.0, -9, -1.5)]:
        gz['head']['position'].append((t, [0, y, zz]))
    gz['jaw'] = {'rotation': pista_mandibula(L, bocado(0.38) + mascar(0.6, 3.5))}
    gz['body'] = {'rotation': [(0, [2, 0, 0]), (L, [2, 0, 0])], 'position': [(0, [0, -0.3, 0]), (L, [0, -0.3, 0])]}
    gz['right_front_leg'] = {'rotation': [(0, [0, 0, 0]), (3.0, [0, 0, 0]), (3.25, [-18, 0, 0]), (3.5, [-6, 0, 0]), (L, [0, 0, 0])],
                             'position': [(0, [0, 0, 0]), (3.0, [0, 0, 0]), (3.15, [0, 1, 0]), (3.4, [0, 0, 0]), (L, [0, 0, 0])]}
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
    mand = []
    for t0, n in [(0.3, 3), (1.9, 4)]:
        for i in range(n):
            mand += bocado(t0 + i * 0.28 + 0.1, abre=16, antes=0.16)
    mand = sorted(mand + mascar(1.2, 1.8, periodo=0.3) + mascar(3.1, 3.95, periodo=0.3), key=lambda k: k[0])
    gz['jaw'] = {'rotation': pista_mandibula(L, mand)}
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
    # Tras los empujones olfatea: el morro da tirones cortos hacia arriba
    sniff = []
    for t0 in (2.32, 2.55, 2.78):
        sniff += [(t0, [42, 0, 0]), (t0 + 0.05, [39, 0, 0]), (t0 + 0.1, [42, 0, 0]), (t0 + 0.15, [39.5, 0, 0]), (t0 + 0.2, [42, 0, 0])]
    rot = sorted(rot + sniff, key=lambda k: k[0])
    gz = {'head': {'rotation': rot, 'position': pos}}
    # Hoza con la boca: la abre al empujar y la cierra al levantar la tierra; luego mastica
    mand = []
    for t0 in (0.2, 0.95, 1.7):
        mand += [(t0, [0, 0, 0]), (t0 + 0.2, [16, 0, 0]), (t0 + 0.36, [3, 0, 0]), (t0 + 0.5, [0, 0, 0])]
    gz['jaw'] = {'rotation': pista_mandibula(L, mand + mascar(2.3, 2.95, periodo=0.3, abre=6, lado=0))}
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
    mand = bocado(0.42, abre=18) + mascar(0.6, 1.4, periodo=0.32) + bocado(1.52, abre=18) + mascar(1.7, 2.5, periodo=0.32) \
        + bocado(2.62, abre=18) + mascar(2.8, 3.5, periodo=0.32)
    gz['jaw'] = {'rotation': pista_mandibula(L, mand)}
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
        'right_front_leg_lower': {'rotation': [(0, [95, 0, 0]), (0.2, [60, 0, 0]), (0.4, [95, 0, 0]), (0.6, [65, 0, 0]), (L, [95, 0, 0])]},
        'left_front_leg_lower': {'rotation': [(0, [65, 0, 0]), (0.2, [100, 0, 0]), (0.4, [65, 0, 0]), (0.6, [95, 0, 0]), (L, [65, 0, 0])]},
        'right_hind_leg': {'rotation': [(0, [40, 0, 0]), (L, [40, 0, 0])]},
        'left_hind_leg': {'rotation': [(0, [40, 0, 0]), (L, [40, 0, 0])]},
        'right_hind_leg_lower': {'rotation': [(0, [-12, 0, 0]), (L, [-12, 0, 0])]},
        'left_hind_leg_lower': {'rotation': [(0, [-12, 0, 0]), (L, [-12, 0, 0])]},
        'head': {'rotation': [(0, [-20, 0, 0]), (0.4, [-26, 0, 4]), (L, [-20, 0, 0])]},
    }
    return keyed(L, tr, loop=True)


def construir(especie):
    anims = {}
    DOWN = BAJADA[especie]
    LIE = lie_pose(DOWN)
    if especie == 'camello':
        # Patas muy largas: sentado, todo plegado debajo, como el camello de verdad (delante de rodillas
        # sobre los carpos; detras el muslo hacia delante bajo la barriga y la cana recogida dentro)
        LIE = with_(LIE,
                    right_front_leg={'position': [0, DOWN, 0], 'rotation': [-80, 0, 0]},
                    left_front_leg={'position': [0, DOWN, 0], 'rotation': [-80, 0, 0]},
                    right_front_leg_lower={'rotation': [160, 0, 0]},
                    left_front_leg_lower={'rotation': [160, 0, 0]},
                    right_hind_leg={'position': [0, DOWN, 0], 'rotation': [-82, 0, 0]},
                    left_hind_leg={'position': [0, DOWN, 0], 'rotation': [-82, 0, 0]},
                    right_hind_leg_lower={'rotation': [-100, 0, 0]},
                    left_hind_leg_lower={'rotation': [-100, 0, 0]})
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
        duty=0.68, amp=33, lift=1.2, bob=0.35, head_nod=3, body_roll=1.5, knee=(55, 40))}
    # Trote: diagonales a la vez.
    anims['trot'] = {'loop': True, 'animation_length': 0.7, 'bones': gait(
        0.7, {'left_front_leg': 0.0, 'right_hind_leg': 0.0, 'right_front_leg': 0.5, 'left_hind_leg': 0.5},
        duty=0.5, amp=40, lift=1.8, bob=0.7, head_nod=4, knee=(75, 55))}
    # Galope: las de atras empujan juntas y el cuerpo cabecea una vez por ciclo.
    anims['gallop'] = {'loop': True, 'animation_length': 0.55, 'bones': gait(
        0.55, {'left_hind_leg': 0.0, 'right_hind_leg': 0.08, 'left_front_leg': 0.5, 'right_front_leg': 0.58},
        duty=0.38, amp=50, lift=2.5, bob=1.2, head_nod=8, body_pitch=6, bob_per_cycle=1, knee=(90, 65))}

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

    # Rumiar (aditivo): mandibula de lado a lado despacio, como los rumiantes de verdad (vaca, oveja,
    # cabra, llama, camello). El cerdo y los caballos no rumian: su clip no mueve nada.
    L = 1.6
    ch = {}
    if especie in CON_BOCA and especie != 'caballo':
        merge(ch, 'jaw', 'rotation', wave(L, lambda u: [3.5 * (0.5 - 0.5 * math.cos(4 * math.pi * u)),
                                                        6 * math.sin(2 * math.pi * u), 0], 16))
    elif especie not in ('cerdo', 'caballo'):
        # Sin boca: el hocico apenas sube y baja al masticar (un grado), sin abrir nada
        merge(ch, 'head', 'rotation', wave(L, lambda u: [1.0 * (0.5 - 0.5 * math.cos(4 * math.pi * u)), 0, 0], 16))
    anims['chew'] = {'loop': True, 'animation_length': L, 'bones': ch}

    # Beber: cabeza baja, hocico en el agua y lengüetazos rapidos (la boca se abre a cada uno).
    L = 2.0
    dr = {}
    # Los caballos llegan al agua con el cuello (que es su hueso head)
    baja, pos = {'caballo': (66, [0, -2, -1]), 'llama': (80, [0, -1, -2])}.get(especie, (48, [0, -8, -2]))
    merge(dr, 'head', 'rotation', wave(L, lambda u: [baja + 4 * max(0.0, math.sin(8 * math.pi * u)), 0, 0], 16))
    merge(dr, 'jaw', 'rotation', wave(L, lambda u: [10 * max(0.0, math.sin(8 * math.pi * u + 0.5)), 0, 0], 32))
    merge(dr, 'head', 'position', [(0, pos), (L, pos)])
    merge(dr, 'body', 'rotation', [(0, [3, 0, 0]), (L, [3, 0, 0])])
    merge(dr, 'right_front_leg', 'rotation', [(0, [-6, 0, 0]), (L, [-6, 0, 0])])
    merge(dr, 'left_front_leg', 'rotation', [(0, [-6, 0, 0]), (L, [-6, 0, 0])])
    anims['drink'] = {'loop': True, 'animation_length': L, 'bones': dr}

    # Tumbarse: primero se arrodilla delante, luego baja detras.
    kneel = with_(STAND,
                  body={'position': [0, -4.5, 0], 'rotation': [14, 0, 0]},
                  head={'position': [0, -6, 0], 'rotation': [10, 0, 0]},
                  # De rodillas sobre los carpos, como las vacas de verdad: cana doblada hacia atras
                  right_front_leg={'position': [0, -6, 0], 'rotation': [-20, 0, 0]},
                  left_front_leg={'position': [0, -6, 0], 'rotation': [-20, 0, 0]},
                  right_front_leg_lower={'rotation': [140, 0, 0]},
                  left_front_leg_lower={'rotation': [140, 0, 0]})
    anims['lie_down'] = keyed(2.0, poses_to_tracks([(0, STAND), (0.8, kneel), (1.0, kneel), (1.7, lerp_pose(LIE, kneel, 0.05)), (2.0, LIE)]))
    anims['lie'] = static(LIE, 4.0)
    # Cabeza quieta: a donde mira lo decide la capa procedural.
    merge(anims['lie']['bones'], 'head', 'rotation', [(0, [8, 0, 0]), (4.0, [8, 0, 0])])
    # Levantarse: primero detras (como las vacas de verdad), luego delante.
    rump_up = with_(LIE,
                    body={'position': [0, -5, 0], 'rotation': [16, 0, 0]},
                    head={'position': [0, -7, 0], 'rotation': [4, 0, 0]},
                    right_hind_leg={'position': [0, -2, 0], 'rotation': [0, 0, 0]},
                    left_hind_leg={'position': [0, -2, 0], 'rotation': [0, 0, 0]},
                    right_hind_leg_lower={'rotation': [0, 0, 0]},
                    left_hind_leg_lower={'rotation': [0, 0, 0]})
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
    for b in ['head', 'body'] + LEGS:
        merge(st, b, 'position', up)
    merge(st, 'head', 'rotation', [(0, [0, 0, 0]), (0.1, [-25, 0, 0]), (0.45, [-15, 0, 0]), (0.8, [0, 0, 0])])
    merge(st, 'body', 'rotation', [(0, [0, 0, 0]), (0.12, [-6, 0, 3]), (0.4, [-2, 0, 0]), (0.8, [0, 0, 0])])
    for b, a in [('right_front_leg', -25), ('left_front_leg', -25), ('right_hind_leg', 10), ('left_hind_leg', 10)]:
        merge(st, b, 'rotation', [(0, [0, 0, 0]), (0.12, [a, 0, 0]), (0.45, [0, 0, 0]), (0.8, [0, 0, 0])])
        k = 35 * knee_sign(b)
        merge(st, knee_name(b), 'rotation', [(0, [0, 0, 0]), (0.12, [k, 0, 0]), (0.45, [0, 0, 0]), (0.8, [0, 0, 0])])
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

    if especie not in CON_BOCA:
        # Sin mandibula en el modelo (ver tools/bocas.py): fuera sus pistas
        for a in anims.values():
            a['bones'].pop('jaw', None)
    elif especie in TOPE_BOCA:
        for a in anims.values():
            topar_mandibula(a['bones'].get('jaw'), *TOPE_BOCA[especie])
    return anims


def topar_mandibula(jaw, abre, lado):
    """Escala la pista de la mandibula para que no abra mas de abre grados ni vaya mas de lado grados de lado."""
    if not jaw or 'rotation' not in jaw:
        return
    rot = jaw['rotation']
    vals = list(rot.values()) if isinstance(rot, dict) else [rot]
    mx = max((v[0] for v in vals), default=0)
    my = max((abs(v[1]) for v in vals), default=0)
    kx = min(1.0, abre / mx) if mx > 0 else 1.0
    ky = min(1.0, lado / my) if my > 0 else 1.0
    f = lambda v: [r(v[0] * kx), r(v[1] * ky), r(v[2])]
    jaw['rotation'] = {t: f(v) for t, v in rot.items()} if isinstance(rot, dict) else f(rot)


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
