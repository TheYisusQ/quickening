"""Genera los JSON de especies de Quickening: Nightfall.

Uso: python generar_especies.py <carpeta species>
(la carpeta es src/main/resources/data/quickening_nightfall/quickening/species)

Los enemigos usan el mismo cerebro que los animales: percepcion, necesidades (el ansia de los no
muertos), decision por utilidad y acciones. Diseno en docs/hostiles.md.
"""
import copy, json, sys

d = sys.argv[1].rstrip('/') + '/'
NF = "quickening_nightfall:"


def C(name, inp, curve=None):
    c = {"name": name, "input": inp}
    if curve is not None:
        c["curve"] = curve
    return c


need = lambda n: {"type": "need", "need": "quickening:" + n}
trait = lambda t: {"type": "trait", "trait": t}
knows = lambda k: {"type": "knows", "kind": k if ":" in k else "quickening:" + k}
prox = lambda k, r: {"type": "proximity", "kind": k if ":" in k else "quickening:" + k, "range": r}
stim = lambda k: {"type": "stimulus", "kind": "quickening:" + k}
cooldown = lambda a, s: {"type": "cooldown", "action": a, "seconds": s}
any_of = lambda *i: {"type": "any", "inputs": list(i)}
NOT = lambda i: {"type": "not", "input": i}
world = lambda t: {"type": t}
lost = lambda s=3: {"type": "lost", "kind": "quickening:prey", "seconds": s}
poly = lambda e: {"type": "polynomial", "exponent": e}
logi = lambda sl, x: {"type": "logistic", "slope": sl, "x_shift": x}
lin = lambda sl, y: {"type": "linear", "slope": sl, "y_shift": y}

P, BANE, KIN = "quickening:prey", NF + "bane", "quickening:kin"

# --- Relaciones ---
# Hostiles.md 5 bis (C): para un no muerto todos los humanos son presa y elige al mas facil y cercano.
HUMANS = {"minecraft:player": P, "minecraft:villager": P, "minecraft:wandering_trader": P,
          "minecraft:witch": P, "#minecraft:illager": P}
# Animales de granja y de campo (los mismos que ya cazaba el husk).
ANIMALS = {f"minecraft:{a}": P for a in ["sheep", "cow", "pig", "chicken", "rabbit", "goat", "camel",
                                          "armadillo", "mooshroom", "horse", "donkey", "llama"]}
ZOMBIE_RELATIONS = {**HUMANS, **ANIMALS, "minecraft:iron_golem": BANE, "#quickening_nightfall:horde": KIN}
# Los esqueletos solo disparan a humanos (y al golem, como en Minecraft); huyen de los lobos.
SKELETON_RELATIONS = {**HUMANS, "minecraft:iron_golem": P, "minecraft:wolf": BANE, "#minecraft:skeletons": KIN}

UNDEAD_NEEDS = {"quickening:hunger": 0, "quickening:thirst": 0, "quickening:social": 0, "quickening:play": 0,
                "quickening:fatigue": 0, "quickening:sleep": 0, "quickening:craving": 1}


def perception(sight, fov, hearing, smell, memory=12, half=30, threat=8):
    return {"sight": sight, "fov": fov, "hearing": hearing, "smell": smell, "memory": memory,
            "memory_half_life": half, "threat_half_life": threat}


# Humanoides: giran rapido, andan de lado al 70 % y de espaldas al 50 % (vision-y-giros.md).
HUMANOID = {"turn_rate": 360, "turn_rate_sprint": 200, "acceleration": 2.5, "pivot_when_stopped": False,
            "strafe_speed": 0.7, "backward_speed": 0.5, "backward_max_distance": 0, "separation": 0.4}
# Los no muertos ven regular de noche y lo compensan con el olfato.
UNDEAD_VISION = {"night_vision": 0.75, "silhouette": "humanoid"}

NOISE_OR_LIGHT = any_of(stim("noise"), stim("light"))
# De noche, o la presa ya muy cerca: de dia a la sombra solo salen a por lo que tienen al lado.
NIGHT_OR_CLOSE = C("de noche, o la presa cerca", any_of(NOT(world("daylight_burns")), prox("prey", 8)))


# --- Acciones comunes de los no muertos ---
def wander():
    return {"id": "quickening:wander", "weight": 0.3, "considerations": [
        C("ansia", need("craving"), lin(0.7, 0.3)), C("activo", trait("activity"), lin(0.6, 0.4))]}


def lethargy():
    return {"id": NF + "lethargy", "weight": 0.45, "inertia": 0.6, "considerations": [
        C("saciado", need("craving"), "inverse"),
        C("nada que oir ni ver", NOISE_OR_LIGHT, "inverse")]}


def investigate():
    return {"id": "quickening:investigate", "weight": 1.2, "inertia": 0.5, "considerations": [
        C("ruido o luz", NOISE_OR_LIGHT, logi(12, 0.2)),
        C("ansia", need("craving"), lin(0.6, 0.4)),
        C("no acaba de mirar", cooldown("quickening:investigate", 15))]}


def explore(w=0.7):
    return {"id": "quickening:explore", "weight": w, "considerations": [
        C("mucha ansia", need("craving"), logi(10, 0.7)), C("no ve presas", knows("prey"), "inverse")]}


def groan():
    return {"id": NF + "groan", "weight": 3.0, "inertia": 1.0, "considerations": [
        C("ve una presa", knows("prey")), C("cerca", prox("prey", 16), poly(0.5)),
        C("no le ha perdido el rastro", NOT(lost())),
        C("no acaba de gemir", cooldown(NF + "groan", 25))]}


def hunt(action=NF + "undead_hunt", w=1.8, extra=None):
    cs = [C("hay presa", knows("prey")), C("no le ha perdido el rastro", NOT(lost())),
          C("cerca", prox("prey", 40), poly(0.5)), C("ansia", need("craving"), lin(0.5, 0.5)),
          # Las crias son impulsivas: van a por todo (hostiles.md, etapa 2).
          C("impulsivo", any_of(world("is_baby"), trait("aggression")), lin(0.6, 0.4))]
    if extra:
        cs.extend(extra)
    return {"id": action, "weight": w, "inertia": 0.6, "considerations": cs}


def search(w=1.5, extra=None):
    cs = [C("le ha perdido el rastro", lost()), C("ansia", need("craving"), lin(0.5, 0.5))]
    if extra:
        cs.extend(extra)
    return {"id": "quickening:search", "weight": w, "inertia": 0.6, "considerations": cs}


def seek_shade():
    return {"id": "quickening:seek_shade", "weight": 2.6, "inertia": 0.4, "considerations": [
        C("el sol le quema", world("daylight_burns")),
        C("no acaba de fallar", cooldown("quickening:seek_shade", 10))]}


def avoid_bane(w=1.4, alone=True, rng=10):
    cs = [C("lo que le destruye", knows(BANE)), C("cerca", prox(BANE, rng), poly(0.5))]
    if alone:
        cs.append(C("va solo", knows("kin"), lin(-0.6, 1)))
    return {"id": NF + "avoid_bane", "weight": w, "inertia": 0.4, "considerations": cs}


def undead(entity, relations, perc, actions, senses=("noise", "light")):
    return {"entity": entity, "social": "solitary", "perception": perc, "senses": list(senses),
            "default_relations": False, "need_rates": dict(UNDEAD_NEEDS), "relations": dict(relations),
            "actions": actions, "locomotion": dict(HUMANOID), "vision": dict(UNDEAD_VISION)}


species = {}

# El husk: no muerto del desierto que no se quema con el sol. Lo mueve el ansia: ve regular, pero oye
# ruidos y le atraen las luces que destacan en la oscuridad. Gime al ver una presa para llamar a la
# horda, persigue a la mas facil (rompe puertas en dificil), la busca si la pierde y, saciado y sin
# nada alrededor, se aletarga. Rodea el agua (si se ahoga se vuelve zombi) y solo huye del golem de
# hierro (si va solo) y de quien le hiere con magia.
species["husk"] = undead("minecraft:husk", ZOMBIE_RELATIONS, perception(16, 200, 16, 6),
                         [wander(), lethargy(), investigate(), explore(), groan(), hunt(), search(), avoid_bane()])

# El zombi: como el husk, pero el sol le quema: al amanecer busca sombra (arboles, techos, cuevas,
# agua) y se queda alli hasta que anochece o llueve; con casco no le hace falta. Prefiere a los
# aldeanos y los convierte en aldeanos zombi como en Minecraft. Las crias son mas rapidas (Minecraft)
# e impulsivas.
species["zombie"] = undead("minecraft:zombie", ZOMBIE_RELATIONS, perception(16, 200, 16, 6),
                           [wander(), lethargy(), investigate(), explore(), groan(), hunt(extra=[NIGHT_OR_CLOSE]),
                            search(extra=[C("de noche", NOT(world("daylight_burns")))]), seek_shade(), avoid_bane()])

# El ahogado: caza desde el agua. De dia solo va a por lo que esta en el agua y, si esta en tierra,
# vuelve al agua; de noche o con lluvia sale a la orilla. Con tridente ataca de lejos manteniendo la
# distancia. Oye a quien nada o rema por encima (ademas de los ruidos de siempre).
WATER_OR_NIGHT = C("de noche, o la presa en el agua",
                   any_of(NOT(world("daylight_burns")), {"type": "target_in_water", "kind": P}))
drowned_relations = {**ZOMBIE_RELATIONS, "minecraft:axolotl": P}
species["drowned"] = undead("minecraft:drowned", drowned_relations, perception(16, 240, 16, 6),
                            [wander(), lethargy(), investigate(), explore(0.6), groan(),
                             hunt(NF + "drowned_hunt", extra=[WATER_OR_NIGHT, C("sin tridente", NOT(world("holding_ranged")))]),
                             hunt(NF + "trident", w=2.0, extra=[WATER_OR_NIGHT, C("con tridente", world("holding_ranged"))]),
                             search(extra=[C("de noche", NOT(world("daylight_burns")))]),
                             {"id": NF + "go_ashore", "weight": 0.9, "inertia": 0.5, "considerations": [
                                 C("de noche o con lluvia", NOT(world("daylight_burns"))),
                                 C("en el agua", world("in_water")),
                                 C("ansia", need("craving"), lin(0.6, 0.4)),
                                 C("no acaba de salir", cooldown(NF + "go_ashore", 40))]},
                             {"id": NF + "return_to_water", "weight": 2.6, "inertia": 0.4, "considerations": [
                                 C("el sol le quema", world("daylight_burns")),
                                 C("fuera del agua", NOT(world("in_water"))),
                                 C("no acaba de fallar", cooldown(NF + "return_to_water", 10))]},
                             avoid_bane()])
# El ahogado nada: sin limite de giro raro, pero mas lento de lado.
species["drowned"]["locomotion"]["strafe_speed"] = 0.6


# Esqueletos: combate a distancia de verdad (hostiles.md, etapa 2). Tambien tienen ansia (no muertos),
# se queman y buscan sombra (menos el parched) y huyen de los lobos. Sin arco, cuerpo a cuerpo.
def skeleton(entity, burns=True):
    ranged_extra = [C("con arco", world("holding_ranged"))]
    melee_extra = [C("sin arco", NOT(world("holding_ranged")))]
    search_extra = []
    if burns:
        ranged_extra.append(NIGHT_OR_CLOSE)
        melee_extra.append(NIGHT_OR_CLOSE)
        search_extra.append(C("de noche", NOT(world("daylight_burns"))))
    actions = [wander(), lethargy(), investigate(), explore(0.6),
               hunt(NF + "skeleton_ranged", w=2.0, extra=ranged_extra),
               hunt("quickening:melee", w=1.6, extra=melee_extra),
               search(1.4, search_extra), avoid_bane(2.2, alone=False, rng=8)]
    if burns:
        actions.append(seek_shade())
    obj = undead(entity, SKELETON_RELATIONS, perception(16, 200, 12, 4), actions, senses=("noise", "light"))
    # Las crias no existen, asi que la impulsividad es solo la agresividad de cada uno.
    return obj


species["skeleton"] = skeleton("minecraft:skeleton")
species["stray"] = skeleton("minecraft:stray")
species["bogged"] = skeleton("minecraft:bogged")
# El parched (esqueleto del desierto) no se quema con el sol, como el husk.
species["parched"] = skeleton("minecraft:parched", burns=False)

for name, obj in species.items():
    with open(d + name + '.json', 'w', encoding='utf-8', newline='\n') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)
        f.write('\n')
print('ok', len(species), sorted(species))
