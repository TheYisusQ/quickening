"""Escribe los perfiles de animacion (quickening/animation/<modelo>.json) de la tanda 2 de animales a
partir de unos comunes (tools/base: cow.json para las adultas, cow_baby.json para las crias) con lo que cambia en
cada especie. Los de la vaca, la oveja y el cerdo se mantienen a mano.

Uso: python quickening-wildlife/tools/perfiles.py

Escalas: las distancias de la vaca (pixeles) van por el largo de sus patas (12, la cria 6); cada
especie las escala por el de las suyas (PATAS). Los giros (rate, rate_sprint) copian turn_rate y
turn_rate_sprint de la locomocion de cada especie (data/.../species).
"""
import copy
import json
import os

DIR = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'quickening_wildlife',
                   'quickening', 'animation')

# Distancias (pixeles) que escalan con el largo de las patas
ESCALAN = {'turn': ['step_lift_front', 'step_lift_hind', 'step_max_shift', 'leg_length'],
           'terrain': ['leg_up', 'leg_down'], 'flinch': ['drop']}


def leer(nombre):
    with open(os.path.join(os.path.dirname(__file__), 'base', nombre + '.json'), encoding='utf-8') as f:
        return json.load(f)


def mezclar(base, cambios):
    for k, v in cambios.items():
        if isinstance(v, dict) and isinstance(base.get(k), dict):
            mezclar(base[k], v)
        else:
            base[k] = copy.deepcopy(v)
    return base


def derivar(base, patas_base, patas, cambios, comentario):
    p = copy.deepcopy(base)
    k = patas / patas_base
    for sec, claves in ESCALAN.items():
        for c in claves:
            if c in p.get(sec, {}):
                p[sec][c] = round(p[sec][c] * k, 3)
    # Las zancadas (bloques por ciclo) tambien van con las patas
    for g in p['gaits']:
        g['stride'] = round(g['stride'] * k, 3)
    p = mezclar(p, cambios)
    p['_comment'] = comentario
    return p


def huesos(eyelids=True, pupils=True, ears=True):
    return {'head': 'head', 'body': 'body',
            'eyelids': ['right_eyelid', 'left_eyelid'] if eyelids else [],
            'pupils': ['right_pupil', 'left_pupil'] if pupils else [],
            'ears': ['right_ear', 'left_ear'] if ears else [],
            'legs': ['right_front_leg', 'left_front_leg', 'right_hind_leg', 'left_hind_leg'], 'tail': None}


def cola_cabra(cria):
    return {
        '_comment': 'Cola corta y levantada (no esta en Minecraft): un tramo inclinado hacia atras. lift_sign 1: levantar la pone mas derecha. Sacudidas rapidas de lado.',
        'bones': ['tail'], 'weights': [1],
        'hang': 0, 'alert_lift': 14, 'fear_lift': 28, 'speed_lift': 5, 'speed_max': 25, 'accel_lift': 1,
        'turn': 0.05, 'turn_max': 20, 'sway': 4, 'sway_rate': 0.5, 'lie_lift': -10,
        'swat': 30, 'swat_min': 2.5 if cria else 3, 'swat_max': 8, 'swat_time': 0.35, 'swat_lift': 6,
        'shiver_chance': 0.2, 'stiffness': 160, 'damping': 12, 'soft': 0.8,
        'lift_min': -20, 'lift_max': 30, 'side_max': 35, 'side_axis': 'z', 'lift_sign': 1,
    }


def perfiles():
    vaca, cria = leer('cow'), leer('cow_baby')
    out = {}
    out['goat'] = derivar(vaca, 12, 10, {
        'bones': mezclar(huesos(pupils=False), {}),
        'look': {'pupil_range_x': 0, 'pupil_range_y': 0, 'pupil_center_x': 0},
        'turn': {'rate': 300, 'rate_sprint': 140},
        'blink': {'eye_height': 2, 'lid_rest': 0.4},
        'terrain': {'pivot_y': 10},
        'tail': cola_cabra(False),
        'reverse': {'backward_head': 6},
    }, 'Cabra (GoatModel con orejas en hueso propio, parpados en el hocico y cola nueva). Sin pupilas: el ojo mide un pixel de ancho. Ver cow.json para el significado de cada valor.')
    out['goat_baby'] = derivar(cria, 6, 5, {
        'bones': huesos(pupils=False),
        'look': {'pupil_range_x': 0, 'pupil_range_y': 0, 'pupil_center_x': 0},
        'turn': {'rate': 300, 'rate_sprint': 140},
        'blink': {'eye_height': 1, 'lid_rest': 0.3},
        'terrain': {'pivot_y': 6},
        'tail': cola_cabra(True),
    }, 'Cria de cabra (BabyGoatModel). Muy torpe, como el resto de crias. Ver cow_baby.json.')
    for nombre, escala, giro in (('horse', 1.1, (140, 45)), ('donkey', 0.87, (140, 50)), ('mule', 0.92, (140, 50))):
        out[nombre] = derivar(vaca, 12, 11, {
            'bones': huesos(),
            'scale': escala,
            'rear_angle': 40,
            'look': {'max_yaw': 40, 'max_pitch_up': 30, 'max_pitch_down': 35, 'pupil_axis': 'z',
                     'pupil_range_x': 0.25, 'pupil_center_x': 0.75, 'pupil_range_y': 0},
            'turn': {'rate': giro[0], 'rate_sprint': giro[1]},
            'blink': {'eye_height': 1, 'lid_rest': 0.3},
            'terrain': {'pivot_y': 12},
            'ears': {'max_out': 25},
            'tail': cola_caballo(),
            'mane': crin(),
            'gaits': [{'clip': 'walk', 'from': 0.15, 'to': 3.4, 'stride': 1.4, 'length': 1.0},
                      {'clip': 'trot', 'from': 3.4, 'to': 5.6, 'stride': 2.3, 'length': 0.65},
                      {'clip': 'gallop', 'from': 5.6, 'to': 99, 'stride': 3.9, 'length': 0.5}],
            'clips': {'rear': 'rear'},
        }, 'Caballo, burro o mula adultos (AbstractEquineModel). El hueso head es el cuello (head_parts de Minecraft); la cabeza es skull. scale: la de Minecraft (caballo 1.1, burro 0.87, mula 0.92). Ojos a los lados: pupilas en Z. Crin en dos tramos y cola en tres. Ver cow.json.')
    for nombre, patas, giro, pupilas in (('horse_baby', 9, (140, 45), True), ('donkey_baby', 8, (140, 50), False),
                                         ('mule_baby', 8, (140, 50), False)):
        out[nombre] = derivar(cria, 6, patas, {
            'bones': huesos(pupils=pupilas),
            'rear_angle': 30,
            'look': {'max_yaw': 40, 'pupil_axis': 'z', 'pupil_range_x': 0.25 if pupilas else 0,
                     'pupil_center_x': 0.75 if pupilas else 0, 'pupil_range_y': 0},
            'turn': {'rate': giro[0], 'rate_sprint': giro[1]},
            'blink': {'eye_height': 1, 'lid_rest': 0.3},
            'terrain': {'pivot_y': 10},
            'ears': {'max_out': 25},
            'tail': mezclar(cola_caballo(), {'bones': ['tail'], 'weights': [1]}),
            'clips': {'rear': 'rear'},
        }, 'Potro, cria de burro o de mula. Sin crin (Minecraft no la modela en las crias); cola de un tramo. Las de burro y mula, ojo de un pixel: solo parpado. Ver cow_baby.json.')
    for nombre, base, h, patas, pivote in (('llama', vaca, 12, 14, 14), ('llama_baby', cria, 6, 7.5, 8)):
        out[nombre] = derivar(base, h, patas, {
            'bones': huesos(pupils=False),
            'look': {'max_yaw': 45, 'pupil_range_x': 0, 'pupil_range_y': 0, 'pupil_center_x': 0},
            'turn': {'rate': 200, 'rate_sprint': 90},
            'blink': {'eye_height': 1, 'lid_rest': 0.3},
            'terrain': {'pivot_y': pivote},
            'ears': {'max_out': 30},
            'tail': cola_llama(nombre == 'llama_baby'),
        }, 'Llama o llama ambulante (LlamaModel: el hueso head es cuello y cabeza a la vez). Orejas en hueso propio, parpados sobre el ojo de 2x2 (sin pupila 3D: no cabe) y cola corta nueva. Ver cow.json.')
    for nombre, base, h, patas, pivote in (('camel', vaca, 12, 21, 20), ('camel_baby', cria, 6, 12.5, 12)):
        out[nombre] = derivar(base, h, patas, {
            'bones': huesos(pupils=False),
            'look': {'max_yaw': 40, 'max_pitch_up': 20, 'max_pitch_down': 30,
                     'pupil_range_x': 0, 'pupil_range_y': 0, 'pupil_center_x': 0},
            'turn': {'rate': 110, 'rate_sprint': 60},
            'blink': {'eye_height': 1, 'lid_rest': 0.45},
            'terrain': {'pivot_y': pivote},
            'ears': {'max_out': 20},
            'tail': cola_camello(nombre == 'camel_baby'),
        }, 'Camello (AdultCamelModel / BabyCamelModel). El hueso head es cuello y cabeza a la vez. Sin pupila (el ojo es una raya): parpado pesado, medio caido en reposo. Sentarse es lo de Minecraft dibujado con el tumbarse comun. La cola de Minecraft es un plano en dos tramos. Ver cow.json.')
    return out


def cola_camello(cria):
    return {
        '_comment': 'Cola plana de Minecraft en dos tramos, colgando. Latigazos lentos contra las moscas.',
        'bones': ['tail', 'tail2'], 'weights': [1, 0.6],
        'hang': 0, 'alert_lift': 6, 'fear_lift': 20, 'speed_lift': 4, 'speed_max': 25, 'accel_lift': 1,
        'turn': 0.05, 'turn_max': 18, 'sway': 3, 'sway_rate': 0.25, 'lie_lift': 0,
        'swat': 30, 'swat_min': 4 if cria else 5, 'swat_max': 12, 'swat_time': 0.7, 'swat_lift': 5, 'shiver_chance': 0.2,
        'stiffness': 70, 'damping': 8, 'soft': 0.8,
        'lift_min': -5, 'lift_max': 45, 'side_max': 35, 'side_axis': 'z', 'lift_sign': -1,
    }


def cola_llama(cria):
    return {
        '_comment': 'Cola corta y lanuda (no esta en Minecraft), colgando. lift_sign -1, como la vaca: levantar la lleva hacia atras.',
        'bones': ['tail'], 'weights': [1],
        'hang': 0, 'alert_lift': 10, 'fear_lift': 25, 'speed_lift': 4, 'speed_max': 20, 'accel_lift': 1,
        'turn': 0.05, 'turn_max': 18, 'sway': 3, 'sway_rate': 0.35, 'lie_lift': -10,
        'swat': 22, 'swat_min': 4 if cria else 5, 'swat_max': 12, 'swat_time': 0.45, 'swat_lift': 5, 'shiver_chance': 0.2,
        'stiffness': 110, 'damping': 10, 'soft': 0.4,
        'lift_min': -15, 'lift_max': 35, 'side_max': 25, 'side_axis': 'z', 'lift_sign': -1,
    }


def cola_caballo():
    return {
        '_comment': 'Cola de Minecraft en tres tramos. Cuelga girada 30 grados; levantar la lleva hacia atras y arriba.',
        'bones': ['tail', 'tail2', 'tail3'], 'weights': [1, 0.5, 0.35],
        'hang': 0, 'alert_lift': 8, 'fear_lift': 30, 'speed_lift': 5, 'speed_max': 40, 'accel_lift': 1.5,
        'turn': 0.07, 'turn_max': 25, 'sway': 3, 'sway_rate': 0.25, 'lie_lift': 0,
        'swat': 35, 'swat_min': 4, 'swat_max': 11, 'swat_time': 0.6, 'swat_lift': 8, 'shiver_chance': 0.3,
        'stiffness': 80, 'damping': 8, 'soft': 0.8,
        'lift_min': -5, 'lift_max': 70, 'side_max': 35, 'side_axis': 'z', 'lift_sign': -1,
    }


def crin():
    return {'_comment': 'Crin de Minecraft en dos tramos: se queda atras al girar y bota de lado con la marcha.',
            'bones': ['mane', 'mane2'], 'turn': 0.06, 'turn_max': 14, 'bounce': 2.5, 'bounce_max': 9,
            'stiffness': 70, 'damping': 7, 'soft': 0.6, 'side_max': 16}


def main():
    for nombre, p in perfiles().items():
        with open(os.path.join(DIR, nombre + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump(p, f, indent=2, ensure_ascii=False)
            f.write('\n')
        print('ok:', nombre)


if __name__ == '__main__':
    main()
