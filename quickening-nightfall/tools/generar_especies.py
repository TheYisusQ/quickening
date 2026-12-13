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


# --- Etapa 3: creeper y arañas (hostiles.md, apartado 8) ---
# Seres vivos: tienen instinto de supervivencia (se retiran malheridos) y no se queman.
night = {"type": "night"}
dark = any_of(night, NOT(world("light_level")))
looked_at = {"type": "looked_at"}
blood = {"type": "pheromone", "pheromone": "quickening:blood"}
powered = {"type": "data", "key": NF + "powered"}


def idle(w=0.25):
    return {"id": "quickening:idle", "weight": w, "considerations": [
        C("tranquilo", knows("prey"), "inverse")]}


def flee_threat(w=2.4, rng=8, extra=None):
    cs = [C("algo que temer", knows("threat")), C("cerca", prox("threat", rng), poly(0.5))]
    if extra:
        cs.extend(extra)
    return {"id": "quickening:flee", "weight": w, "inertia": 0.4, "considerations": cs}


# El creeper: cazador al acecho. Lo mueve la curiosidad por los jugadores (el ansia del motor, que
# sube despacio y no debilita). Se acerca por la espalda y se queda quieto si le miras; solo se
# hincha cuando esta al lado y se desinfla si te alejas. Huye de gatos y ocelotes salvo cargado.
CREEPER_NEEDS = dict(UNDEAD_NEEDS)
CREEPER_NEEDS["quickening:craving"] = 0.6
species["creeper"] = {
    "entity": "minecraft:creeper", "social": "solitary", "perception": perception(16, 200, 12, 4),
    "senses": ["noise", "light"], "default_relations": False, "need_rates": CREEPER_NEEDS,
    "relations": {"minecraft:player": P, "minecraft:cat": "quickening:threat", "minecraft:ocelot": "quickening:threat",
                  "minecraft:creeper": KIN},
    "locomotion": {"turn_rate": 300, "turn_rate_sprint": 200, "acceleration": 2.0, "pivot_when_stopped": True,
                   "strafe_speed": 0.6, "backward_speed": 0.4, "backward_max_distance": 2, "separation": 0.4},
    "vision": {"night_vision": 0.6, "silhouette": "humanoid"},
    "actions": [
        idle(), wander(),
        {"id": "quickening:investigate", "weight": 1.0, "inertia": 0.5, "considerations": [
            C("ruido o luz", NOISE_OR_LIGHT, logi(12, 0.2)), C("curiosidad", trait("curiosity"), lin(0.6, 0.4)),
            C("no acaba de mirar", cooldown("quickening:investigate", 15))]},
        {"id": NF + "creeper_stalk", "weight": 1.8, "inertia": 0.6, "considerations": [
            C("hay un jugador", knows("prey")), C("no le ha perdido el rastro", NOT(lost())),
            C("curiosidad", need("craving"), lin(0.5, 0.5)), C("cerca", prox("prey", 32), poly(0.5))]},
        {"id": NF + "swell", "weight": 3.0, "inertia": 0.8, "considerations": [
            C("hay un jugador", knows("prey")), C("al lado", prox("prey", 6), logi(14, 0.35)),
            C("no le ha perdido el rastro", NOT(lost()))]},
        search(1.3),
        flee_threat(3.2, 8, [C("no cargado", powered, "inverse")]),
    ]}


def spider(entity, hunt_action, sight, smell, extra_relations=None):
    rel = {"minecraft:player": P, "minecraft:chicken": P, "minecraft:rabbit": P, "minecraft:frog": P,
           "minecraft:parrot": P, "minecraft:iron_golem": P, "minecraft:armadillo": "quickening:threat",
           "minecraft:spider": KIN, "minecraft:cave_spider": KIN}
    if extra_relations:
        rel.update(extra_relations)
    needs = {"quickening:hunger": 1, "quickening:thirst": 0, "quickening:social": 0, "quickening:play": 0,
             "quickening:fatigue": 1, "quickening:sleep": 0, "quickening:craving": 0, "quickening:collection": 0}
    hunting_time = C("de noche o a oscuras", dark, logi(10, 0.5))
    return {
        "entity": entity, "social": "solitary", "perception": perception(sight, 270, 12, smell),
        "senses": ["noise", "light"], "default_relations": False, "need_rates": needs, "relations": rel,
        # Las arañas se mueven en cualquier direccion (decisiones.md, 4 de diciembre).
        "locomotion": {"turn_rate": 540, "turn_rate_sprint": 360, "acceleration": 3.0, "pivot_when_stopped": False,
                       "strafe_speed": 1.0, "backward_speed": 0.9, "backward_max_distance": 0, "separation": 0.3},
        "vision": {"night_vision": 0.9, "silhouette": "spider"},
        "actions": [
            idle(0.2), wander(),
            {"id": "quickening:shelter", "weight": 2.0, "inertia": 0.5, "considerations": [
                C("de dia", night, "inverse"), C("nada que la provoque", world("hurt_recently"), "inverse"),
                C("no acaba de fallar", cooldown("quickening:shelter", 20))]},
            {"id": "quickening:defend", "weight": 3.0, "inertia": 0.6, "considerations": [
                C("la han provocado", world("hurt_recently"))]},
            {"id": hunt_action, "weight": 1.8, "inertia": 0.6, "considerations": [
                C("hay presa", knows("prey")), C("no le ha perdido el rastro", NOT(lost())),
                C("cerca", prox("prey", 24), poly(0.5)), C("hambre", need("hunger"), lin(0.6, 0.4)), hunting_time]},
            {"id": "quickening:ambush", "weight": 1.5, "inertia": 0.7, "considerations": [
                C("hay presa", knows("prey")), C("aun lejos", prox("prey", 6), "inverse"),
                C("cauta", trait("boldness"), lin(-0.6, 1)), C("sin mucha hambre", need("hunger"), lin(-0.8, 1)), hunting_time,
                C("no acaba de esperar", cooldown("quickening:ambush", 30))]},
            {"id": "quickening:follow_scent", "weight": 1.4, "inertia": 0.5, "considerations": [
                C("huele sangre", blood, logi(10, 0.15)), C("hambre", need("hunger"), lin(0.8, 0.2)), hunting_time,
                C("no acaba de seguir uno", cooldown("quickening:follow_scent", 20))]},
            {"id": "quickening:investigate", "weight": 1.0, "inertia": 0.5, "considerations": [
                C("ruido o luz", NOISE_OR_LIGHT, logi(12, 0.2)), C("hambre", need("hunger"), lin(0.6, 0.4)),
                hunting_time, C("no acaba de mirar", cooldown("quickening:investigate", 15))]},
            {"id": NF + "weave", "weight": 1.6, "inertia": 0.5, "considerations": [
                C("de noche", night), C("sin presa cerca", prox("prey", 16), "inverse"),
                C("no acaba de tejer", cooldown(NF + "weave", 90), poly(3))]},
            search(1.3, [hunting_time]),
            flee_threat(2.6, 6),
            {"id": NF + "spider_retreat", "weight": 2.8, "inertia": 0.5, "considerations": [
                C("malherida", world("health_low"), logi(12, 0.65)), C("con quien pelea", knows("prey"))]},
        ]}


# La araña: depredadora con hambre real (hostiles.md, etapa 3). Teje, acecha desde arriba, salta.
species["spider"] = spider("minecraft:spider", NF + "spider_hunt", 16, 10)
# La araña de cueva: igual, mas pequeña; envenena y se aparta tras cada mordisco.
species["cave_spider"] = spider("minecraft:cave_spider", NF + "cave_spider_hunt", 12, 8)


# --- Etapa 4: enderman, bruja, slime, cubo de magma y phantom (hostiles.md, apartado 8) ---
def needs_only(**rates):
    base = {"quickening:hunger": 0, "quickening:thirst": 0, "quickening:social": 0, "quickening:play": 0,
            "quickening:fatigue": 0, "quickening:sleep": 0, "quickening:craving": 0}
    for k, v in rates.items():
        base["quickening:" + k] = v
    return base


health_low = world("health_low")

# El enderman: pacifico salvo que le mires a los ojos o le pegues (entonces el codigo le hace recordar
# al culpable como presa durante 2 minutos). Colecciona bloques. Caza endermites.
species["enderman"] = {
    "entity": "minecraft:enderman", "social": "solitary", "perception": perception(32, 180, 12, 2, half=60),
    "senses": ["noise"], "default_relations": False, "need_rates": needs_only(collection=1, fatigue=0.5),
    "relations": {"minecraft:endermite": P, "minecraft:enderman": KIN},
    "locomotion": dict(HUMANOID), "vision": {"night_vision": 0.8, "silhouette": "humanoid"},
    "actions": [
        idle(0.3),
        {"id": "quickening:wander", "weight": 0.35, "considerations": [C("activo", trait("activity"), lin(0.6, 0.4))]},
        {"id": "quickening:collect", "weight": 1.0, "inertia": 0.8, "considerations": [
            C("ganas de coleccionar", need("collection"), logi(10, 0.6)), C("tranquilo", knows("prey"), "inverse"),
            C("no acaba de fallar", cooldown("quickening:collect", 30))]},
        {"id": NF + "enderman_hunt", "weight": 3.0, "inertia": 0.7, "considerations": [
            C("alguien a quien odia", knows("prey")), C("no le ha perdido el rastro", NOT(lost(6))),
            C("no muy lejos", prox("prey", 64), poly(0.3))]},
        search(1.4),
    ]}

# La bruja: vive cerca de su casa, lanza pociones desde una distancia comoda y se retira malherida.
species["witch"] = {
    "entity": "minecraft:witch", "social": "solitary", "perception": perception(16, 200, 12, 4),
    "senses": ["noise", "light"], "default_relations": False, "need_rates": needs_only(craving=0.5, fatigue=1),
    "relations": {"minecraft:player": P, "minecraft:iron_golem": "quickening:threat", "minecraft:witch": KIN},
    "locomotion": dict(HUMANOID), "vision": {"night_vision": 0.6, "silhouette": "humanoid"},
    "actions": [
        idle(0.3),
        {"id": "quickening:wander", "weight": 0.3, "considerations": [
            C("cerca de casa", {"type": "data", "key": NF + "far_from_home"}, "inverse")]},
        {"id": NF + "go_home", "weight": 1.2, "inertia": 0.6, "considerations": [
            C("lejos de casa", {"type": "data", "key": NF + "far_from_home"}, logi(10, 0.4)),
            C("tranquila", knows("prey"), "inverse")]},
        {"id": NF + "witch_potions", "weight": 2.0, "inertia": 0.6, "considerations": [
            C("hay presa", knows("prey")), C("no le ha perdido el rastro", NOT(lost())),
            C("cerca", prox("prey", 20), poly(0.5)), C("ganas", need("craving"), lin(0.4, 0.6))]},
        {"id": "quickening:investigate", "weight": 0.8, "inertia": 0.5, "considerations": [
            C("ruido o luz", NOISE_OR_LIGHT, logi(12, 0.2)), C("cerca de casa", {"type": "data", "key": NF + "far_from_home"}, "inverse"),
            C("no acaba de mirar", cooldown("quickening:investigate", 20))]},
        search(1.2),
        {"id": NF + "witch_retreat", "weight": 2.8, "inertia": 0.5, "considerations": [
            C("malherida", health_low, logi(12, 0.6)), C("con quien pelea", knows("prey"))]},
        flee_threat(2.4, 8),
    ]}


def cube(entity, extra_prey):
    rel = {"minecraft:player": P, "minecraft:iron_golem": P, "minecraft:frog": "quickening:threat", entity: KIN}
    for e in extra_prey:
        rel[e] = P
    tiny = {"type": "data", "key": NF + "tiny"}
    return {
        "entity": entity, "social": "solitary", "perception": perception(16, 270, 8, 4),
        "senses": ["noise"], "default_relations": False, "need_rates": needs_only(hunger=1, social=1),
        "relations": rel, "vision": {"night_vision": 0.5, "silhouette": "block"},
        "actions": [
            idle(0.15),
            {"id": "quickening:wander", "weight": 0.35, "considerations": [C("activo", trait("activity"), lin(0.6, 0.4))]},
            {"id": NF + "cube_hunt", "weight": 2.0, "inertia": 0.6, "considerations": [
                C("hay presa", knows("prey")), C("no le ha perdido el rastro", NOT(lost())),
                C("cerca", prox("prey", 16), poly(0.5)), C("hambre", need("hunger"), lin(0.5, 0.5))]},
            {"id": NF + "follow_bigger", "weight": 0.9, "inertia": 0.5, "considerations": [
                C("quiere compañia", need("social"), lin(0.7, 0.3)), C("sin presa", knows("prey"), "inverse"),
                C("no acaba de fallar", cooldown(NF + "follow_bigger", 10))]},
            search(1.0, [C("hambre", need("hunger"), lin(0.5, 0.5))]),
            flee_threat(2.6, 8, [C("pequeño", tiny)]),
        ]}


# El slime y el cubo de magma: saltan hacia la presa con hambre de verdad; los pequeños siguen a los
# grandes y huyen de las ranas.
species["slime"] = cube("minecraft:slime", ["minecraft:chicken", "minecraft:rabbit"])
species["magma_cube"] = cube("minecraft:magma_cube", [])

# El phantom: vueltas en el aire y picados sobre la presa, en grupo pequeño. Huye de los gatos.
species["phantom"] = {
    "entity": "minecraft:phantom", "social": "solitary", "perception": perception(64, 320, 16, 0),
    "senses": ["noise"], "default_relations": False, "need_rates": dict(UNDEAD_NEEDS),
    "relations": {"minecraft:player": P, "minecraft:cat": "quickening:threat", "minecraft:phantom": KIN},
    "vision": {"night_vision": 0.9, "silhouette": "flying"},
    "actions": [
        {"id": NF + "phantom_circle", "weight": 0.3, "considerations": []},
        {"id": NF + "phantom_swoop", "weight": 2.0, "inertia": 0.7, "considerations": [
            C("hay presa", knows("prey")), C("no le ha perdido el rastro", NOT(lost(6))),
            C("cerca", prox("prey", 64), poly(0.3)), C("ansia", need("craving"), lin(0.5, 0.5)),
            C("ningun gato cerca", prox("threat", 24), "inverse")]},
        flee_threat(3.0, 24),
    ]}

# --- Etapa 6: guardian, breeze y creaking (hostiles.md, apartado 8). El anciano va a Bosses. ---
far_home = {"type": "data", "key": NF + "far_from_home"}

# El guardian: territorial. Ataca con el rayo (habilidad con carga) a quien entra en su territorio y
# guarda la distancia; vuelve a casa si se aleja. Ve bien bajo el agua y nota a los nadadores.
species["guardian"] = {
    "entity": "minecraft:guardian", "social": "solitary", "perception": perception(24, 300, 16, 0),
    "senses": ["noise"], "default_relations": False, "need_rates": needs_only(craving=0.4),
    "relations": {"minecraft:player": P, "minecraft:squid": P, "minecraft:glow_squid": P, "minecraft:axolotl": P,
                  "minecraft:guardian": KIN, "minecraft:elder_guardian": KIN},
    "vision": {"night_vision": 0.9, "silhouette": "other"},
    "actions": [
        idle(0.3),
        {"id": "quickening:wander", "weight": 0.35, "considerations": [C("cerca de casa", far_home, "inverse")]},
        {"id": NF + "guardian_home", "weight": 1.4, "inertia": 0.6, "considerations": [
            C("lejos de casa", far_home, logi(10, 0.3))]},
        {"id": NF + "guardian_beam", "weight": 2.2, "inertia": 0.7, "considerations": [
            C("hay presa", knows("prey")), C("no le ha perdido el rastro", NOT(lost(4))),
            C("cerca", prox("prey", 24), poly(0.4)), C("ansia", need("craving"), lin(0.4, 0.6)),
            C("no acaba de fallar", cooldown(NF + "guardian_beam", 4))]},
        search(0.8, [C("cerca de casa", far_home, "inverse")]),
    ]}

# El breeze: pelea como en Minecraft (saltos, cargas de viento, devuelve proyectiles), pero Quickening
# decide cuando, contra quien y si busca a quien ha perdido. Fuera de la pelea vaga y curiosea.
species["breeze"] = {
    "entity": "minecraft:breeze", "social": "solitary", "perception": perception(24, 300, 16, 0),
    "senses": ["noise"], "default_relations": False, "need_rates": needs_only(craving=0.6),
    "relations": {"minecraft:player": P, "minecraft:iron_golem": P, "minecraft:breeze": KIN},
    "vision": {"night_vision": 0.8, "silhouette": "other"},
    "actions": [
        idle(0.25),
        {"id": "quickening:wander", "weight": 0.4, "considerations": [C("activo", trait("activity"), lin(0.6, 0.4))]},
        {"id": "quickening:investigate", "weight": 0.9, "inertia": 0.5, "considerations": [
            C("ruido", stim("noise"), logi(12, 0.2)), C("no acaba de mirar", cooldown("quickening:investigate", 15))]},
        {"id": NF + "breeze_fight", "weight": 2.4, "inertia": 0.8, "considerations": [
            C("hay presa", knows("prey")), C("no le ha perdido el rastro", NOT(lost(5))),
            C("cerca", prox("prey", 24), poly(0.4))]},
        search(1.2),
    ]}

# El creaking: sus reglas de Minecraft siguen tal cual (quieto si le miran, atado a su corazon); solo
# persigue a quien le ha despertado mirandole y, si no, vaga despacio cerca del corazon.
awake = {"type": "data", "key": NF + "active"}
species["creaking"] = {
    "entity": "minecraft:creaking", "social": "solitary", "perception": perception(24, 200, 12, 0),
    "senses": ["noise"], "default_relations": False, "need_rates": needs_only(craving=0.5),
    "relations": {"minecraft:player": P},
    "vision": {"night_vision": 0.9, "silhouette": "humanoid"},
    "actions": [
        idle(0.2),
        {"id": NF + "creaking_wander", "weight": 0.35, "considerations": [C("dormido", awake, "inverse")]},
        {"id": NF + "creaking_hunt", "weight": 2.5, "inertia": 0.8, "considerations": [
            C("despierto", awake), C("hay presa", knows("prey")), C("no le ha perdido el rastro", NOT(lost(5)))]},
        search(1.2, [C("despierto", awake)]),
    ]}

# --- Etapa 7: Nether y End (hostiles.md, apartado 8). Hoglin y strider van a Wildlife, piglins a Folk. ---
THREAT = "quickening:threat"

# El piglin zombificado: neutral. Nadie es presa por relacion: solo quien le provoca, por el rencor de
# grupo de la API (pegar a uno enfada a todos los de 32 bloques durante 40 s). Entonces caza como un
# no muerto; despues vuelve a vagar en grupo.
species["zombified_piglin"] = undead(
    "minecraft:zombified_piglin", {"minecraft:zombified_piglin": KIN}, perception(16, 200, 12, 4),
    [idle(0.3), wander(), lethargy(),
     {"id": NF + "undead_hunt", "weight": 2.4, "inertia": 0.7, "considerations": [
         C("alguien a quien odia", knows("prey")), C("no le ha perdido el rastro", NOT(lost(8))),
         C("no muy lejos", prox("prey", 48), poly(0.3))]},
     search(1.4)], senses=("noise",))
species["zombified_piglin"]["need_rates"] = needs_only(craving=0.3)

# El zoglin: un hoglin no muerto que ataca a todo lo que se mueve (menos creepers y otros zoglins) y lo
# lanza por los aires (golpe de Minecraft). Sin miedo a nada.
ZOGLIN_PREY = {**HUMANS, **ANIMALS, "minecraft:iron_golem": P, "minecraft:snow_golem": P, "minecraft:piglin": P,
               "minecraft:piglin_brute": P, "minecraft:hoglin": P, "minecraft:strider": P, "minecraft:wolf": P,
               "minecraft:fox": P, "minecraft:zombie": P, "minecraft:skeleton": P, "minecraft:spider": P,
               "minecraft:zoglin": KIN}
species["zoglin"] = undead("minecraft:zoglin", ZOGLIN_PREY, perception(16, 240, 12, 8),
                           [idle(0.2), wander(), investigate(), explore(0.6), hunt("quickening:melee", w=2.0),
                            search(1.3)], senses=("noise",))
species["zoglin"]["locomotion"] = {"turn_rate": 240, "turn_rate_sprint": 160, "acceleration": 2.0,
                                   "pivot_when_stopped": True, "strafe_speed": 0.5, "backward_speed": 0.4,
                                   "backward_max_distance": 1, "separation": 0.6}
species["zoglin"]["vision"] = {"night_vision": 0.75, "silhouette": "large_quadruped"}

# El esqueleto wither: cuerpo a cuerpo con la espada (el golpe marchita, de Minecraft). No se quema.
# Caza jugadores, piglins y gólems; teme a los lobos solo si va solo.
WITHER_RELATIONS = {**SKELETON_RELATIONS, "minecraft:piglin": P, "minecraft:piglin_brute": P,
                    "minecraft:wither_skeleton": KIN}
species["wither_skeleton"] = undead("minecraft:wither_skeleton", WITHER_RELATIONS, perception(16, 200, 12, 4),
                                    [wander(), lethargy(), investigate(), explore(0.6),
                                     hunt("quickening:melee", w=2.0), search(1.4), avoid_bane(1.6, alone=True, rng=8)])

# El ghast: flota despacio y escupe bolas de fuego desde lejos guardando la distancia.
species["ghast"] = {
    "entity": "minecraft:ghast", "social": "solitary", "perception": perception(64, 300, 32, 0, half=40),
    "senses": ["noise"], "default_relations": False, "need_rates": needs_only(craving=0.5),
    "relations": {"minecraft:player": P, "minecraft:ghast": KIN},
    "vision": {"night_vision": 0.9, "silhouette": "flying"},
    "actions": [
        idle(0.2),
        {"id": NF + "ghast_float", "weight": 0.4, "considerations": [C("activo", trait("activity"), lin(0.6, 0.4))]},
        {"id": NF + "ghast_fireball", "weight": 2.2, "inertia": 0.7, "considerations": [
            C("hay presa", knows("prey")), C("no le ha perdido el rastro", NOT(lost(5))),
            C("a tiro", prox("prey", 64), poly(0.3))]},
    ]}

# El blaze: pelea como en Minecraft (rafagas de bolas de fuego, sube a la altura de la presa); fuera de la
# pelea vaga cerca de su generador e investiga ruidos. Avisa a los suyos si le pegan (rencor de grupo).
species["blaze"] = {
    "entity": "minecraft:blaze", "social": "solitary", "perception": perception(48, 300, 16, 0),
    "senses": ["noise"], "default_relations": False, "need_rates": needs_only(craving=0.6),
    "relations": {"minecraft:player": P, "minecraft:blaze": KIN},
    "vision": {"night_vision": 1.0, "silhouette": "humanoid"},
    "actions": [
        idle(0.25),
        {"id": "quickening:wander", "weight": 0.35, "considerations": [C("activo", trait("activity"), lin(0.6, 0.4))]},
        {"id": "quickening:investigate", "weight": 0.8, "inertia": 0.5, "considerations": [
            C("ruido", stim("noise"), logi(12, 0.2)), C("no acaba de mirar", cooldown("quickening:investigate", 15))]},
        {"id": NF + "blaze_fight", "weight": 2.4, "inertia": 0.8, "considerations": [
            C("hay presa", knows("prey")), C("no le ha perdido el rastro", NOT(lost(5))),
            C("cerca", prox("prey", 48), poly(0.4))]},
        search(1.0),
    ]}

# El endermite: bicho pequeño y de vida corta (Minecraft lo hace desaparecer a los 2 minutos). Muerde al
# jugador y huye de los endermen, que lo cazan.
species["endermite"] = {
    "entity": "minecraft:endermite", "social": "solitary", "perception": perception(12, 270, 8, 6),
    "senses": ["noise"], "default_relations": False, "need_rates": needs_only(craving=0.8),
    "relations": {"minecraft:player": P, "minecraft:enderman": THREAT, "minecraft:endermite": KIN},
    "vision": {"night_vision": 0.8, "silhouette": "small"},
    "actions": [
        idle(0.2),
        {"id": "quickening:wander", "weight": 0.4, "considerations": [C("activo", trait("activity"), lin(0.6, 0.4))]},
        {"id": "quickening:melee", "weight": 2.0, "inertia": 0.6, "considerations": [
            C("hay presa", knows("prey")), C("no le ha perdido el rastro", NOT(lost())),
            C("cerca", prox("prey", 12), poly(0.5)), C("ansia", need("craving"), lin(0.5, 0.5))]},
        flee_threat(3.0, 10),
    ]}

# El shulker: no se mueve (solo se teletransporta, como en Minecraft). Se asoma de vez en cuando; con
# una presa a tiro abre el caparazon y dispara balas que hacen levitar; al acabar lo cierra.
species["shulker"] = {
    "entity": "minecraft:shulker", "social": "solitary", "perception": perception(20, 360, 8, 0),
    "senses": ["noise"], "default_relations": False, "need_rates": needs_only(craving=0.5),
    "relations": {"minecraft:player": P, "minecraft:shulker": KIN},
    "vision": {"night_vision": 1.0, "silhouette": "block"},
    "actions": [
        idle(0.3),
        {"id": NF + "shulker_peek", "weight": 0.35, "considerations": [
            C("tranquilo", knows("prey"), "inverse"), C("no acaba de asomarse", cooldown(NF + "shulker_peek", 4))]},
        {"id": NF + "shulker_fight", "weight": 2.4, "inertia": 0.8, "considerations": [
            C("hay presa", knows("prey")), C("no le ha perdido el rastro", NOT(lost(3))),
            C("a tiro", prox("prey", 20), poly(0.3))]},
    ]}

# --- Etapa 8: golems, ghast feliz y allay (alcance.md). Protegen con Guard de la API (behavior.Golems);
# lo que Minecraft hace con el jugador (montar el ghast feliz, el allay llevando objetos, el golem de cobre
# ordenando cofres) se deja a Minecraft con VanillaRoutine. ---
data = lambda k: {"type": "data", "key": k}
GOLEM_PREY = {"#quickening_nightfall:golem_prey": P}
GOLEM_LOCO = {"turn_rate": 180, "turn_rate_sprint": 120, "acceleration": 1.5, "pivot_when_stopped": True,
              "strafe_speed": 0.4, "backward_speed": 0.3, "backward_max_distance": 1, "separation": 0.8}


def guard_return(w=1.8):
    return {"id": "quickening:guard_return", "weight": w, "inertia": 0.6, "considerations": [
        C("lejos de su zona o de su protegido", data("quickening:guard_far"), logi(10, 0.2))]}


def golem_fight(action, w, rng):
    return {"id": action, "weight": w, "inertia": 0.7, "considerations": [
        C("hay un monstruo o alguien a quien odia", knows("prey")), C("no le ha perdido el rastro", NOT(lost(5))),
        C("cerca", prox("prey", rng), poly(0.4)),
        C("sin alejarse mucho de lo que protege", data("quickening:guard_far"), "inverse")]}


# El golem de hierro: protector de su aldea (32 bloques de donde aparecio) o de quien lo construyo.
species["iron_golem"] = {
    "entity": "minecraft:iron_golem", "social": "solitary", "perception": perception(24, 200, 16, 0),
    "senses": ["noise"], "default_relations": False, "need_rates": needs_only(),
    "relations": {**GOLEM_PREY, "minecraft:villager": KIN, "minecraft:iron_golem": KIN},
    "locomotion": GOLEM_LOCO, "vision": {"night_vision": 0.6, "silhouette": "humanoid"},
    "actions": [
        idle(0.3),
        {"id": "quickening:patrol", "weight": 0.4, "considerations": [C("activo", trait("activity"), lin(0.6, 0.4))]},
        guard_return(),
        golem_fight("quickening:melee", 2.2, 24),
        {"id": NF + "golem_flower", "weight": 0.5, "considerations": [
            C("un aldeano o golem de cobre al lado", {"type": "entity_near", "entity": "#minecraft:candidate_for_iron_golem_gift", "range": 6}),
            C("de dia", world("night"), "inverse"), C("tranquilo", knows("prey"), "inverse"),
            C("hace mucho del ultimo regalo", cooldown(NF + "golem_flower", 240))]},
    ]}

# El golem de nieve: bolas de nieve a los monstruos (orden de Minecraft); acompaña a quien lo construyo.
species["snow_golem"] = {
    "entity": "minecraft:snow_golem", "social": "solitary", "perception": perception(16, 200, 12, 0),
    "default_relations": False, "need_rates": needs_only(),
    "relations": {**GOLEM_PREY, "minecraft:creeper": P, "minecraft:snow_golem": KIN},
    "vision": {"night_vision": 0.6, "silhouette": "humanoid"},
    "actions": [
        idle(0.3),
        {"id": "quickening:patrol", "weight": 0.45, "considerations": [C("activo", trait("activity"), lin(0.6, 0.4))]},
        guard_return(),
        golem_fight(NF + "snow_golem_fight", 2.2, 16),
    ]}

# El golem de cobre: ordena cofres con su cerebro de Minecraft; huye de los monstruos que se le acercan.
species["copper_golem"] = {
    "entity": "minecraft:copper_golem", "social": "solitary", "perception": perception(12, 240, 12, 0),
    "default_relations": False, "need_rates": needs_only(),
    "relations": {"#minecraft:zombies": THREAT, "#minecraft:raiders": THREAT, "minecraft:copper_golem": KIN},
    "vision": {"night_vision": 0.5, "silhouette": "small"},
    "actions": [
        idle(0.2),
        {"id": NF + "copper_work", "weight": 0.8, "inertia": 0.3, "considerations": [
            C("tranquilo", knows("threat"), "inverse")]},
        flee_threat(2.4, 6),
    ]}

# El ghast feliz: el adulto salvaje flota por su cuenta; con jugadores (cria, arnes, atado, montado,
# quieto o tentado con bolas de nieve) manda Minecraft.
species["happy_ghast"] = {
    "entity": "minecraft:happy_ghast", "social": "solitary", "perception": perception(32, 300, 16, 0),
    "default_relations": False, "need_rates": needs_only(),
    "relations": {"minecraft:happy_ghast": KIN},
    "vision": {"night_vision": 0.8, "silhouette": "flying"},
    "actions": [
        {"id": "quickening:idle", "weight": 0.3, "considerations": []},
        {"id": NF + "ghast_float", "weight": 0.45, "considerations": [C("activo", trait("activity"), lin(0.6, 0.4))]},
        {"id": NF + "happy_ghast_tended", "weight": 3.0, "inertia": 0.3, "considerations": [
            C("con jugadores o tentado", any_of(data(NF + "tended"), world("tempted")))]},
    ]}

# El allay: sin objeto vaga, descansa y duerme (lo que tenia en Wildlife); con un objeto en la mano manda
# su cerebro de Minecraft: recoge objetos iguales y se los lleva al jugador o al bloque musical.
species["allay"] = {
    "entity": "minecraft:allay", "social": "solitary", "perception": perception(16, 300, 16, 4, half=25),
    "need_rates": {"quickening:hunger": 0, "quickening:thirst": 0, "quickening:social": 0, "quickening:play": 0,
                   "quickening:craving": 0},
    "default_relations": False,
    "locomotion": {"turn_rate": 540, "turn_rate_sprint": 360, "acceleration": 4, "pivot_when_stopped": False,
                   "strafe_speed": 0, "backward_speed": 0.0, "backward_max_distance": 0, "separation": 0.4},
    "vision": {"night_vision": 0.5},
    "actions": [
        {"id": "quickening:idle", "weight": 0.4, "considerations": [
            C("ahorra energia con hambre", need("hunger"),
              {"type": "logistic", "slope": 12, "exponent": 0.65, "x_shift": 0.8, "y_shift": 0.375})]},
        {"id": "quickening:wander", "weight": 0.3, "considerations": [
            C("actividad", trait("activity"), lin(0.6, 0.4)),
            C("ahorra energia", need("hunger"), {"type": "logistic", "slope": -10, "x_shift": 0.75}),
            C("de dia", world("night"), "inverse")]},
        {"id": "quickening:rest", "weight": 0.8, "considerations": [
            C("cansancio", need("fatigue"), poly(2))]},
        {"id": "quickening:sleep", "weight": 1, "inertia": 0.5, "considerations": [
            C("sueno", need("sleep"), poly(1.5)), C("noche", world("night"), logi(10, 0.6)),
            C("tranquilo", need("safety"), "inverse")]},
        {"id": NF + "allay_fetch", "weight": 3.0, "inertia": 0.5, "considerations": [
            C("lleva un objeto que le gusta", world("holding_item"))]},
    ]}

for name, obj in species.items():
    with open(d + name + '.json', 'w', encoding='utf-8', newline='\n') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)
        f.write('\n')
print('ok', len(species), sorted(species))
