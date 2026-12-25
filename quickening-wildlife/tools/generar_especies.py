"""Genera los JSON de especies de Quickening: Wildlife. Uso: python gen_species2.py <carpeta species>"""
import copy, json, os, sys
d = sys.argv[1].rstrip('/') + '/'


def C(name, inp, curve=None):
    c = {"name": name, "input": inp}
    if curve is not None:
        c["curve"] = curve
    return c

need = lambda n: {"type": "need", "need": "quickening:" + n}
trait = lambda t: {"type": "trait", "trait": t}
knows = lambda k: {"type": "knows", "kind": "quickening:" + k}
poly = lambda e: {"type": "polynomial", "exponent": e}
logi = lambda sl, x: {"type": "logistic", "slope": sl, "x_shift": x}
lin = lambda sl, y: {"type": "linear", "slope": sl, "y_shift": y}

def drink():
    return {"id": "quickening:drink", "weight": 1.1, "inertia": 0.3, "considerations": [
        C("sed", need("thirst"), poly(1.5)), C("sabe donde hay agua", knows("water")),
        C("tranquilo", need("safety"), "inverse")]}

def search_water(w=0.7):
    return {"id": "quickening:explore", "weight": w, "considerations": [
        C("sed", need("thirst"), logi(10, 0.55)), C("no sabe donde hay agua", knows("water"), "inverse")]}

def flee(weight=3, bold=-0.5, rng=16):
    return {"id": "quickening:flee", "weight": weight, "inertia": 0.4, "considerations": [
        C("hay amenaza", knows("threat")),
        C("amenaza", {"type": "stimulus", "kind": "quickening:threat"}, logi(15, 0.35)),
        # Raiz cuadrada: cuenta mucho en cuanto se acerca y vale 0 fuera de su alcance, para no
        # elegir huir de algo que ya esta lejos.
        C("cerca", {"type": "proximity", "kind": "quickening:threat", "range": rng}, poly(0.5)),
        C("miedo", trait("boldness"), lin(bold, 1))]}

# Quedarse quieta: poco atractivo normalmente, pero con mucha hambre y nada que comer a la vista
# el animal ahorra energia en vez de vagar (de 0,15 sin hambre a casi 0,4 con hambre maxima).
idle = {"id": "quickening:idle", "weight": 0.4, "considerations": [
    C("ahorra energia con hambre", need("hunger"),
      {"type": "logistic", "slope": 12, "exponent": 0.65, "x_shift": 0.8, "y_shift": 0.375})]}
# Con mucha hambre ya no le quedan fuerzas para pasear ni para recorrer el terreno.
STARVING = C("sin fuerzas", need("hunger"), logi(-15, 0.9))

def wander(day_only=True, w=0.3):
    cs = [C("actividad", trait("activity"), lin(0.6, 0.4)), C("ahorra energia", need("hunger"), logi(-10, 0.75))]
    if day_only:
        cs.append(C("de dia", {"type": "night"}, "inverse"))
    return {"id": "quickening:wander", "weight": w, "considerations": cs}

rest = {"id": "quickening:rest", "weight": 0.8, "considerations": [C("cansancio", need("fatigue"), poly(2))]}

def sleep():
    return {"id": "quickening:sleep", "weight": 1, "inertia": 0.5, "considerations": [
        C("sueno", need("sleep"), poly(1.5)), C("noche", {"type": "night"}, logi(10, 0.6)),
        C("tranquilo", need("safety"), "inverse")]}

def socialize(w=0.7):
    return {"id": "quickening:socialize", "weight": w, "considerations": [
        C("soledad", need("social"), poly(1.5)), C("ve a los suyos", knows("kin")),
        C("sociable", trait("sociability"), lin(0.6, 0.4))]}

def eat(action_id="quickening_wildlife:graze"):
    cs = [C("hambre", need("hunger"), poly(1.5)), C("tranquilo", need("safety"), "inverse")]
    if action_id == "quickening_wildlife:browse":
        cs.append(C("sabe donde hay comida", knows("food")))
    return {"id": action_id, "weight": 1, "inertia": 0.3, "considerations": cs}

def search_food(w=0.7):
    return {"id": "quickening:explore", "weight": w, "considerations": [
        C("hambre", need("hunger"), logi(10, 0.55)), STARVING, C("no sabe donde hay comida", knows("food"), "inverse")]}

def hunt(w=1.5, rng=32):
    return {"id": "quickening:hunt", "weight": w, "inertia": 0.5, "considerations": [
        C("hambre", need("hunger"), logi(10, 0.45)), C("hay presa", knows("prey")),
        C("cerca", {"type": "proximity", "kind": "quickening:prey", "range": rng}, poly(0.5)),
        C("valiente", trait("boldness"), lin(0.5, 0.5))]}

def search_prey(extra=None):
    cs = [C("hambre", need("hunger"), logi(10, 0.5)), STARVING, C("no ve presas", knows("prey"), "inverse")]
    if extra:
        cs.append(extra)
    return {"id": "quickening:explore", "weight": 0.8, "considerations": cs}


# --- Lo basico que antes hacia la IA de Minecraft ---
def mate():
    return {"id": "quickening:mate", "weight": 1.6, "inertia": 0.4, "considerations": [
        C("enamorado y con pareja cerca", {"type": "in_love"}), C("tranquilo", need("safety"), "inverse")]}

def tempted():
    return {"id": "quickening:tempted", "weight": 1.0, "inertia": 0.3, "considerations": [
        C("alguien con su comida", {"type": "tempted"}, poly(0.5)), C("tranquilo", need("safety"), "inverse"),
        C("curioso", trait("curiosity"), lin(0.6, 0.4))]}

def follow_parent():
    return {"id": "quickening:follow_parent", "weight": 0.9, "considerations": [
        C("es una cria", {"type": "is_baby"}), C("hay un adulto cerca", {"type": "has_parent_nearby"})]}

def defend(weight=2.5):
    return {"id": "quickening:defend", "weight": weight, "inertia": 0.5, "considerations": [
        C("le han atacado", {"type": "hurt_recently"}),
        C("agresivo", trait("aggression"), lin(0.6, 0.4)), C("valiente", trait("boldness"), lin(0.6, 0.4))]}

def surface():
    return {"id": "quickening:surface", "weight": 4.0, "inertia": 0.6, "considerations": [
        C("se ahoga", {"type": "air_low"}, logi(12, 0.55))]}

# Que especies crian, siguen a quien lleva su comida y tienen crias que siguen a los adultos
# (las que en Minecraft son "animales"). Los peces, el calamar, el delfin, el renacuajo, el allay y
# el murcielago no.
NOT_ANIMALS = {"cod", "salmon", "tropical_fish", "pufferfish", "squid", "glow_squid", "dolphin", "tadpole", "allay", "bat", "silverfish"}
# Quien planta cara si le atacan (peso de defenderse). El resto huye.
DEFENDERS = {"wolf": 3.0, "polar_bear": 3.5, "dolphin": 2.5, "panda": 2.5, "fox": 2.0, "axolotl": 2.5,
              "cat": 1.5, "ocelot": 1.5, "pig": 1.2,
              # 0.31.0: la cabra planta cara embistiendo (tiene cuernos y fuerza de ataque).
              "goat": 2.4}
# Quien necesita salir a respirar.
AIR_BREATHERS_IN_WATER = {"dolphin"}

def baby_play():
    # Las crias juegan a perseguirse; si no hay otra cria cerca falla y espera un poco.
    return {"id": "quickening_wildlife:baby_play", "weight": 1.0, "inertia": 0.5, "considerations": [
        C("es una cria", {"type": "is_baby"}), C("ganas de jugar", need("play"), poly(1.2)),
        C("jugueton", trait("playfulness"), lin(0.6, 0.4)), C("tranquilo", need("safety"), "inverse"),
        C("no acaba de intentarlo", {"type": "cooldown", "action": "quickening_wildlife:baby_play", "seconds": 10})]}

def add_basics(name, obj):
    acts = obj["actions"]
    if name not in NOT_ANIMALS:
        acts += [mate(), tempted(), follow_parent(), baby_play()]
        rates_ = obj["need_rates"]
        rates_["quickening:play"] = max(rates_.get("quickening:play", 0), 1)
    if name in DEFENDERS:
        acts.append(defend(DEFENDERS[name]))
    if name in AIR_BREATHERS_IN_WATER:
        acts.append(surface())
    return obj


# --- Comportamientos propios de cada especie (Quickening: Wildlife), elegidos por utilidad ---
W = "quickening_wildlife:"

def prox(kind, rng):
    return {"type": "proximity", "kind": "quickening:" + kind, "range": rng}

def any_of(*inputs):
    return {"type": "any", "inputs": list(inputs)}

def special(action_id, weight, *considerations, inertia=0.4):
    return {"id": W + action_id, "weight": weight, "inertia": inertia, "considerations": list(considerations)}

def cooldown(action, seconds):
    return {"type": "cooldown", "action": action if ":" in action else W + action, "seconds": seconds}

def kin_doing(action, rng):
    return {"type": "kin_doing", "action": W + action, "range": rng}

CALM = C("tranquilo", need("safety"), "inverse")
# Rebanos con centinela: mientras unos pastan con la cabeza baja (perciben menos), uno vigila.
SENTINELS = {"sheep", "cow", "horse", "donkey", "mule", "llama", "trader_llama", "goat", "camel"}

def replace_action(obj, old_id, new_action):
    obj["actions"] = [new_action if a["id"] == old_id else a for a in obj["actions"]]

def add_specials(name, obj):
    acts = obj["actions"]
    if name == "goat":
        # Embiste si le atacan o, si es agresiva, a quien se mete en su sitio. Cansa: no lo repite sin parar.
        acts.append(special("ram", 2.2,
                            C("le atacan o alguien cerca", any_of({"type": "hurt_recently"}, prox("player", 10)), poly(0.5)),
                            C("agresiva", trait("aggression"), lin(0.8, 0.2)),
                            C("con fuerzas", need("fatigue"), "inverse"), inertia=0.8))
    if name == "armadillo":
        # Con el peligro muy cerca se enrolla; algo mas lejos, huye.
        acts.append(special("curl_up", 3.8, C("hay amenaza", knows("threat")),
                            C("muy cerca", prox("threat", 8), poly(0.5)), inertia=0.8))
    if name == "axolotl":
        acts.append(special("play_dead", 5.0, C("le atacan", {"type": "hurt_recently"}),
                            C("malherido", {"type": "health_low"}, logi(10, 0.5)), inertia=1.0))
    if name == "frog":
        replace_action(obj, "quickening:hunt", special("tongue", 1.3,
                       C("hambre", need("hunger"), logi(10, 0.45)), C("hay presa", knows("prey")),
                       C("cerca", prox("prey", 12), poly(0.5)), inertia=0.5))
    if name in ("llama", "trader_llama"):
        # 0.41.0: ya no escupe a quien le pega a la primera; Llamas.java decide cuando avisa, escupe
        # o hace de guardiana (dato quickening_wildlife:escupir) y aqui solo pesa mas que huir.
        acts.append(special("spit", 4.0, C("tiene a quien escupir", {"type": "data", "key": W + "escupir"}),
                            C("agresiva", trait("aggression"), lin(0.3, 0.7)), inertia=0.6))
    if name == "pufferfish":
        acts.append(special("puff", 4.0, C("hay amenaza", knows("threat")), C("cerca", prox("threat", 6), poly(0.5)),
                            inertia=0.6))
    if name in ("squid", "glow_squid"):
        acts.append(special("ink", 4.0, C("le atacan", {"type": "hurt_recently"}), inertia=0.8))
    if name in ("fox", "cat", "ocelot"):
        for a in acts:
            if a["id"] == "quickening:hunt":
                a["id"] = W + "stalk"
    if name == "fox":
        # El zorro duerme de dia hecho un ovillo.
        acts.append(special("nap", 1.0, C("sueno", need("sleep"), poly(1.5)), C("de dia", {"type": "night"}, logi(-12, 0.45)),
                            C("tranquilo", need("safety"), "inverse"), inertia=0.6))
    if name == "camel":
        replace_action(obj, "quickening:rest", special("lie_down", 0.9, C("cansancio", need("fatigue"), poly(1.5)), inertia=0.6))
    if name == "panda":
        acts.append(special("panda_play", 0.8, C("ganas de jugar", need("play"), poly(1.5)),
                            C("juguet\u00f3n", trait("playfulness"), lin(0.6, 0.4)), C("tranquilo", need("safety"), "inverse")))
    if name == "polar_bear":
        replace_action(obj, "quickening:defend", special("bear_charge", 3.5, C("le atacan", {"type": "hurt_recently"}),
                       C("agresivo", trait("aggression"), lin(0.4, 0.6)), inertia=0.6))
    if name == "turtle":
        acts.append(special("lay_egg", 3.0, C("lleva huevos", {"type": "has_egg"}), C("tranquila", need("safety"), "inverse"),
                            inertia=0.9))
    if name == "sniffer":
        replace_action(obj, "quickening_wildlife:forage", special("dig", 1.0, C("hambre", need("hunger"), poly(1.2)),
                       C("tranquilo", need("safety"), "inverse"), inertia=0.9))
    if name == "allay":
        acts.append(special("fetch", 1.5, C("lleva un objeto que le gusta", {"type": "holding_item"}), inertia=0.5))
    if name in SENTINELS:
        acts.append(special("watch", 0.9, C("en rebano", knows("kin")), C("adulto", {"type": "is_baby"}, "inverse"),
                            C("nadie vigila", kin_doing("watch", 20), "inverse"),
                            C("le toca", cooldown("watch", 120)),
                            C("sin mucha hambre", need("hunger"), logi(-10, 0.7)),
                            C("valiente", trait("boldness"), lin(0.6, 0.4)), inertia=0.7))
    if name == "rabbit":
        # Antes de huir golpea el suelo para avisar a los demas.
        acts.append(special("thump", 4.2, C("hay amenaza", knows("threat")), C("a la vista", prox("threat", 16), poly(0.5)),
                            C("no acaba de avisar", cooldown("thump", 20)), inertia=1.0))
    if name == "wolf":
        acts.append(special("howl", 1.0, C("descansado de aullar", cooldown("howl", 120)),
                            C("noche, manada lejos o le oye aullar", any_of({"type": "night"}, {"type": "leader_far", "range": 32},
                                                                          kin_doing("howl", 64)), logi(10, 0.5)),
                            CALM, C("sociable", trait("sociability"), lin(0.5, 0.5)), inertia=0.8))
    if name in ("wolf", "fox"):
        acts.append(special("mark", 0.5, C("descansado de marcar", cooldown("mark", 90)), CALM,
                            C("sin hambre", need("hunger"), logi(-10, 0.6))))
        acts.append(special("avoid_marks", 2.0, C("huele a un rival",
                            {"type": "pheromone", "pheromone": "quickening:mark", "foreign": True}, logi(10, 0.4)),
                            STARVING, inertia=0.6))
    if name == "fox":
        # El zorro caza tambien sin mucha hambre y entierra lo que le sobra para luego.
        for a in acts:
            if a["id"] == W + "stalk":
                a["considerations"][0] = C("hambre", need("hunger"), logi(10, 0.25))
        acts.append(special("bury", 1.6, C("le sobra comida", {"type": "data", "key": "quickening_wildlife:cache"}, poly(0.3)),
                            CALM, inertia=0.9))
        acts.append(special("dig_cache", 1.3, C("hambre", need("hunger"), logi(10, 0.4)),
                            C("recuerda su escondite", {"type": "knows", "kind": "quickening_wildlife:cache"}), CALM, inertia=0.7))
    if name == "pig":
        acts.append(special("wallow", 1.0, C("calor", {"type": "temperature"}, logi(12, 0.38)),
                            C("de dia", {"type": "night"}, "inverse"), C("sin lluvia", {"type": "raining"}, "inverse"),
                            C("sabe donde hay barro o agua", any_of({"type": "knows", "kind": "quickening_wildlife:wallow"}, knows("water"))),
                            C("le apetece", cooldown("wallow", 300)), CALM, inertia=0.8))
    if name == "chicken":
        for a in acts:
            if a["id"] == "quickening:sleep":
                a["id"] = W + "roost_high"
    if name == "dolphin":
        acts.append(special("escort_boat", 1.2, C("barco cerca", {"type": "entity_near", "entity": "#minecraft:boat", "range": 24}, poly(0.5)),
                            C("sin hambre", need("hunger"), "inverse"), C("jugueton", trait("playfulness"), lin(0.6, 0.4)), inertia=0.7))
    if name == "dolphin":
        acts.append(special("leap", 0.7, C("ganas de jugar", need("play"), poly(1.5)),
                            C("sin hambre", need("hunger"), "inverse"), C("juguet\u00f3n", trait("playfulness"), lin(0.6, 0.4))))
    if name == "strider":
        acts.append(special("warm_up", 3.0, C("tiene frio", {"type": "data", "key": "quickening_wildlife:cold"}),
                            inertia=0.8))
    if name == "hoglin":
        acts.append(special("hoglin_charge", 2.6,
                            C("le atacan o alguien cerca", any_of({"type": "hurt_recently"}, prox("player", 8)), poly(0.5)),
                            C("agresivo", trait("aggression"), lin(0.6, 0.4)),
                            C("con fuerzas", need("fatigue"), "inverse"),
                            C("sin hongos deformados cerca", {"type": "data", "key": "quickening_wildlife:repelled"}, "inverse"),
                            inertia=0.7))
    if name == "silverfish":
        acts.append(special("swarm", 3.5, C("ataque o alarma", any_of({"type": "hurt_recently"},
                            {"type": "pheromone", "pheromone": "quickening:alarm"}), logi(10, 0.3)),
                            C("hay a quien morder", any_of({"type": "hurt_recently"}, knows("threat"))), inertia=0.7))
        acts.append(special("hide_in_stone", 0.8, CALM, C("nada alrededor", knows("threat"), "inverse"),
                            C("no acaba de intentarlo", cooldown("hide_in_stone", 30)), inertia=0.6))
    return obj

water = {"minecraft:water": "quickening:water"}
T, P = "quickening:threat", "quickening:prey"

def perception(sight, fov, hearing, smell, memory=12, half=25):
    return {"sight": sight, "fov": fov, "hearing": hearing, "smell": smell, "memory": memory, "memory_half_life": half}

def rates(hunger, thirst=1, social=1, play=0):
    # El ansia es de los no muertos: los animales no la tienen.
    return {"quickening:hunger": hunger, "quickening:thirst": thirst, "quickening:social": social, "quickening:play": play,
            "quickening:craving": 0}

def herbivore(entity, social, perc, rt, threats, food="quickening_wildlife:graze_gentle", flee_args=(3, -0.5, 16),
              soc_w=0.7):
    return {"entity": entity, "social": social, "perception": perc, "need_rates": rt, 
            "relations": {t: T for t in threats}, "block_relations": water,
            "actions": [idle, wander(), eat(food), drink(), search_water(), flee(*flee_args), rest, sleep(),
                        socialize(soc_w)]}

def predator(entity, social, perc, rt, prey, threats, hunt_w=1.4, flee_args=(3, -0.6, 12), sleeps=True,
             extra_actions=(), search_extra=None):
    rel = {p: P for p in prey}
    rel.update({t: T for t in threats})
    actions = [idle, wander(False), search_prey(search_extra), hunt(hunt_w), drink(), flee(*flee_args), rest]
    if sleeps:
        actions.append(sleep())
    actions.extend(extra_actions)
    return {"entity": entity, "social": social, "perception": perc, "need_rates": rt, "relations": rel, "block_relations": water, "actions": actions}

def fish(entity, social, threats, perc=None):
    """Peces: nadan, van en banco (si social es herd) y huyen. Viven en el agua: sin sed ni hambre por ahora."""
    acts = [idle, wander(False, 0.4), flee(3, -0.5, 10), rest]
    if social != "solitary":
        acts.append(socialize(0.6))
    return {"entity": entity, "social": social, "perception": perc or perception(12, 300, 10, 6),
            "need_rates": rates(0, 0, 0.8 if social != "solitary" else 0),
            "relations": {t: T for t in threats}, "actions": acts}

wolves = ["minecraft:wolf"]
fish_eaters = ["minecraft:dolphin", "minecraft:polar_bear", "minecraft:player"]
species = {
    # --- herbivoros de rebaño ---
    # Solo la oveja deja el cesped en tierra al pastar, como en Minecraft; los demas no lo estropean.
    "sheep": herbivore("minecraft:sheep", "herd", perception(16, 300, 14, 6), rates(3, 1, 1.5), wolves,
                       food="quickening_wildlife:graze"),
    "cow": herbivore("minecraft:cow", "herd", perception(16, 300, 12, 8), rates(2, 1.2, 1.2), wolves,
                     flee_args=(2.5, -0.6, 12), soc_w=0.8),
    # La champiñaca vive en islas sin monstruos ni depredadores: no tiene instinto de peligro.
    # Ve y oye poco, no reconoce amenazas por sí sola ("default_relations": false), solo teme lo
    # que la golpea, huye con poca fuerza y se le olvida enseguida.
    "mooshroom": {**herbivore("minecraft:mooshroom", "herd", perception(10, 240, 8, 6, 8, 20), rates(2, 1.2, 1.2), [],
                              food="quickening_wildlife:forage", flee_args=(1.2, -0.3, 6), soc_w=0.8),
                  "default_relations": False},
    "horse": herbivore("minecraft:horse", "herd", perception(20, 320, 16, 10), rates(2, 1.3, 1.3), wolves,
                       flee_args=(3, -0.5, 18)),
    "donkey": herbivore("minecraft:donkey", "herd", perception(18, 320, 18, 10), rates(1.5, 1, 1), wolves,
                        flee_args=(2.5, -0.4, 14)),
    "mule": herbivore("minecraft:mule", "herd", perception(18, 320, 18, 10), rates(1.5, 1, 1), wolves,
                      flee_args=(2.5, -0.4, 14)),
    # Las llamas hacen de guardianas ante lobos y zorros (Llamas.java); de las personas se apartan.
    "llama": {**herbivore("minecraft:llama", "herd", perception(18, 300, 14, 10), rates(1.5, 0.8, 1.2), wolves)},
    "trader_llama": {**herbivore("minecraft:trader_llama", "herd", perception(18, 300, 14, 10), rates(1.5, 0.8, 1.2), wolves)},
    # --- picotean u hozan ---
    # El cerdo recuerda los charcos de barro para revolcarse con calor.
    "pig": {**herbivore("minecraft:pig", "pair", perception(14, 300, 12, 16), rates(2.5, 1.2, 1), wolves,
                        food="quickening_wildlife:forage", flee_args=(2.5, -0.5, 12), soc_w=0.5),
            "block_relations": {**water, "minecraft:mud": "quickening_wildlife:wallow"}},
    "chicken": herbivore("minecraft:chicken", "herd", perception(14, 300, 12, 4),
                         rates(3, 1, 1),
                         ["minecraft:fox", "minecraft:cat", "minecraft:ocelot", "minecraft:wolf"],
                         food="quickening_wildlife:forage", flee_args=(3.5, -0.4, 12), soc_w=0.6),
    "rabbit": herbivore("minecraft:rabbit", "colony", perception(14, 340, 18, 10, 12, 30), rates(2.5, 0.8, 0.6),
                        ["minecraft:wolf", "minecraft:fox", "minecraft:player", "minecraft:cat", "minecraft:ocelot"],
                        food="quickening_wildlife:nibble", flee_args=(3.5, -0.4, 10), soc_w=0.4),
    # --- ramonean una planta concreta ---
    # El panda come bambu, es perezoso (pasea poco, descansa mucho) y conserva sus gestos de
    # Minecraft (rodar, estornudar, sentarse).
    "panda": {"entity": "minecraft:panda", "social": "solitary", "perception": perception(14, 200, 12, 18),
              "need_rates": rates(2.5, 1, 0, 1),
              "block_relations": {"minecraft:bamboo": "quickening:food", **water},
              "actions": [idle, wander(w=0.2), eat("quickening_wildlife:browse"), search_food(), drink(),
                          flee(2, -0.5, 10),
                          {"id": "quickening:rest", "weight": 1.0, "considerations": [C("cansancio", need("fatigue"), poly(1.5))]},
                          sleep()]},
    # La tortuga come hierba marina y conserva su IA de Minecraft para volver a su playa y poner huevos.
    "turtle": {"entity": "minecraft:turtle", "social": "colony", "perception": perception(12, 260, 10, 12),
               "need_rates": rates(1, 0, 0.5),
               "block_relations": {"minecraft:seagrass": "quickening:food", "minecraft:tall_seagrass": "quickening:food"},
               "actions": [idle, wander(w=0.25), eat("quickening_wildlife:browse"), search_food(0.5),
                           flee(2, -0.5, 8), rest, sleep(), socialize(0.3)]},
    # --- en el agua ---
    # Los peces en banco conservan su IA de Minecraft para seguir al guia del banco.
    "cod": fish("minecraft:cod", "herd", fish_eaters),
    "salmon": fish("minecraft:salmon", "herd", fish_eaters),
    "tropical_fish": fish("minecraft:tropical_fish", "herd", fish_eaters),
    # Los calamares se mueven empujandose solos; conservan su IA para soltar tinta y huir si les hieren.
    "squid": fish("minecraft:squid", "herd", ["minecraft:dolphin", "minecraft:axolotl", "minecraft:player"]),
    "glow_squid": fish("minecraft:glow_squid", "solitary", ["minecraft:axolotl", "minecraft:player"]),
    # El pez globo se defiende hinchandose con su IA de Minecraft.
    "pufferfish": fish("minecraft:pufferfish", "solitary", ["minecraft:player"]),
    # --- en el aire ---
    # El loro vuela en bandada; sin hambre por ahora (come semillas que todavia no sabe buscar volando).
    "parrot": {"entity": "minecraft:parrot", "social": "herd", "perception": perception(20, 300, 16, 6),
               "need_rates": rates(0, 0, 1),
               "relations": {"minecraft:ocelot": T, "minecraft:cat": T},
               "actions": [idle, wander(True, 0.4), flee(3, -0.5, 12), rest, sleep(), socialize(0.7)]},
    # --- con cerebro de Minecraft ---
    # Quickening les deja el destino en la memoria de su cerebro; el cerebro conserva lo propio de cada
    # uno (embestir, sacar la lengua, hacerse el muerto, rodar como una bola, escarbar...).
    # La cabra vive en las montañas con lobos cerca: rebuscan entre la hierba y embisten con su IA.
    "goat": herbivore("minecraft:goat", "herd", perception(20, 320, 16, 10), rates(1.5, 1, 1), wolves,
                      food="quickening_wildlife:forage"),
    # El camello aguanta mucho sin comer ni beber; mordisquea la hierba seca del desierto.
    "camel": herbivore("minecraft:camel", "herd", perception(20, 300, 14, 12), rates(0.5, 0.3, 0.8), [],
                       food="quickening_wildlife:nibble"),
    # El armadillo busca bichos en el suelo; ante el peligro se enrolla con su IA de Minecraft.
    "armadillo": herbivore("minecraft:armadillo", "solitary", perception(12, 260, 14, 16),
                           rates(1.5, 0.8, 0), wolves, food="quickening_wildlife:forage", soc_w=0.2),
    # El sniffer es enorme y lento: casi nada le da miedo. Escarba semillas con su IA de Minecraft.
    "sniffer": herbivore("minecraft:sniffer", "pair", perception(14, 240, 10, 32), rates(0.8, 0.8, 0.6), [],
                         food="quickening_wildlife:forage", soc_w=0.4),
    # La rana caza (por ahora mordiendo; la lengua llega con sus comportamientos propios).
    "frog": {"entity": "minecraft:frog", "social": "colony", "perception": perception(12, 300, 12, 6),
             "need_rates": rates(1, 0.5, 0.5),
             "relations": {"minecraft:slime": P, "minecraft:magma_cube": P}, "block_relations": water,
             "actions": [idle, wander(False, 0.3), hunt(1.3, 12), drink(), flee(3, -0.5, 8), rest, sleep(), socialize(0.4)]},
    # El renacuajo vive en el agua; lo cazan los ajolotes.
    "tadpole": fish("minecraft:tadpole", "herd", ["minecraft:axolotl"]),
    # El ajolote caza peces, renacuajos y calamares.
    "axolotl": {"entity": "minecraft:axolotl", "social": "solitary", "perception": perception(14, 300, 12, 10),
                "need_rates": rates(1, 0, 0),
                "relations": {"minecraft:tropical_fish": P, "minecraft:cod": P, "minecraft:salmon": P,
                              "minecraft:tadpole": P, "minecraft:squid": P, "minecraft:glow_squid": P},
                "actions": [idle, wander(False, 0.35), hunt(1.4, 16), flee(2, -0.5, 8), rest]},
    # El nautilo recorre el océano despacio.
    "nautilus": fish("minecraft:nautilus", "solitary", ["minecraft:dolphin", "minecraft:player"]),
    # El allay vuela cerca de quien le da objetos; su IA de Minecraft hace lo importante (recoger).
    "allay": {"entity": "minecraft:allay", "social": "solitary", "perception": perception(16, 300, 16, 4),
              "need_rates": rates(0, 0, 0),
              "actions": [idle, wander(True, 0.3), rest, sleep()]},
    # El murcielago: de dia se cuelga a dormir de un techo, de noche vuela; huye si algo se le acerca.
    "bat": {"entity": "minecraft:bat", "social": "colony", "perception": perception(16, 300, 24, 6),
            "need_rates": rates(0, 0, 0.3), "relations": {"minecraft:player": T, "minecraft:cat": T, "minecraft:ocelot": T},
            "actions": [idle, wander(False, 0.5),
                        {"id": "quickening_wildlife:roost", "weight": 1.2, "inertia": 0.6, "considerations": [
                            C("de dia", {"type": "night"}, logi(-12, 0.45)), C("tranquilo", need("safety"), "inverse")]},
                        flee(3, -0.5, 6)]},
    # La abeja: colonia con feromonas. Poliniza dejando rastro, vuelve a la colmena con nectar, de
    # noche o con lluvia, y pica a quien ataca a la colonia cuando huele la alarma.
    "bee": {"entity": "minecraft:bee", "social": "colony", "perception": perception(16, 300, 10, 20),
            "need_rates": rates(1, 0, 0),
            "block_relations": {"#minecraft:bee_attractive": "quickening:food", "#minecraft:beehives": "quickening:shelter"},
            "actions": [idle, wander(True, 0.3),
                        {"id": "quickening_wildlife:pollinate", "weight": 1.2, "inertia": 0.5, "considerations": [
                            C("sin nectar", {"type": "has_nectar"}, "inverse"),
                            C("de dia", {"type": "night"}, logi(-12, 0.45)),
                            C("sin lluvia", {"type": "raining"}, "inverse"),
                            C("hambre de la colonia", need("hunger"), lin(0.5, 0.5))]},
                        {"id": "quickening_wildlife:return_hive", "weight": 1.6, "inertia": 0.6, "considerations": [
                            C("nectar, noche, lluvia o cansancio", {"type": "any", "inputs": [
                                {"type": "has_nectar"}, {"type": "raining"},
                                {"type": "night"}, need("fatigue")]}, logi(12, 0.55))]},
                        {"id": "quickening_wildlife:sting", "weight": 3.5, "inertia": 0.7, "considerations": [
                            C("ataque o alarma", {"type": "any", "inputs": [
                                {"type": "hurt_recently"}, {"type": "pheromone", "pheromone": "quickening:alarm"}]}, logi(10, 0.3)),
                            C("hay a quien picar", {"type": "any", "inputs": [{"type": "hurt_recently"}, knows("threat")]}),
                            C("agresiva", trait("aggression"), lin(0.6, 0.4))]},
                        rest]},
    # --- depredadores ---
    "wolf": predator("minecraft:wolf", "pack", perception(24, 200, 20, 16, 16, 30), rates(1.5, 1, 1.2),
                     ["minecraft:sheep", "minecraft:rabbit", "minecraft:fox", "minecraft:chicken"],
                     ["minecraft:llama", "minecraft:trader_llama", "minecraft:polar_bear"], hunt_w=1.5,
                     flee_args=(2, -0.8, 12),
                     search_extra=C("no sigue a nadie", {"type": "leader_far", "range": 16}, "inverse"),
                     extra_actions=[{"id": "quickening:follow_leader", "weight": 0.6, "considerations": [
                         C("lejos del lider", {"type": "leader_far", "range": 16}, poly(0.7)),
                         C("sociable", trait("sociability"), lin(0.5, 0.5))]}, socialize(0.6)]),
    # El zorro duerme de dia con su IA de Minecraft (por eso no lleva "sleep").
    "fox": predator("minecraft:fox", "solitary", perception(20, 220, 24, 20, 12, 30), rates(1.5, 1, 0),
                    ["minecraft:rabbit", "minecraft:chicken"],
                    ["minecraft:wolf", "minecraft:polar_bear", "minecraft:player"], sleeps=False),
    "cat": predator("minecraft:cat", "solitary", perception(18, 220, 20, 14, 12, 30), rates(1.5, 1, 0),
                    ["minecraft:rabbit", "minecraft:chicken"], ["minecraft:wolf", "minecraft:player"],
                    hunt_w=1.3, flee_args=(2.5, -0.6, 8)),
    "ocelot": predator("minecraft:ocelot", "solitary", perception(20, 220, 20, 14, 12, 30), rates(1.5, 1, 0),
                       ["minecraft:chicken", "minecraft:rabbit"], ["minecraft:wolf", "minecraft:player"],
                       hunt_w=1.4, flee_args=(3, -0.5, 14)),
    # El delfin caza peces en grupo y conserva su IA de Minecraft para respirar, saltar y jugar.
    "dolphin": {**predator("minecraft:dolphin", "pack", perception(24, 300, 32, 8), rates(1.2, 0, 1, 1),
                           ["minecraft:cod", "minecraft:salmon", "minecraft:squid"], [], hunt_w=1.4, sleeps=False,
                           extra_actions=[socialize(0.6)])},
    "polar_bear": predator("minecraft:polar_bear", "solitary", perception(20, 200, 16, 32, 12, 30), rates(0.6, 1, 0),
                           ["minecraft:cod", "minecraft:salmon", "minecraft:rabbit", "minecraft:fox"], [],
                           hunt_w=1.4, flee_args=(1, -0.9, 8)),
    # --- Nether ---
    # El strider vive en los lagos de lava: fuera de ella tiene frio y vuelve. Va en grupo, casi nada
    # le caza, no come ni bebe (por ahora) y le atraen los hongos deformados (tentacion de Minecraft).
    "strider": {"entity": "minecraft:strider", "social": "herd", "perception": perception(16, 300, 16, 8),
                "need_rates": rates(0, 0, 0.8),
                "block_relations": {"minecraft:lava": "quickening_wildlife:lava"},
                "actions": [idle, wander(False, 0.3), flee(2, -0.5, 8), rest, socialize(0.6)]},
    # El hoglin pasta en el nylium del bosque carmesi, va en manada y carga contra quien se le
    # acerca. Le dan miedo los hongos deformados, los portales y las anclas de reaparicion.
    "hoglin": {**herbivore("minecraft:hoglin", "herd", perception(16, 280, 16, 16), rates(2, 0, 1), [],
                           food="quickening_wildlife:forage", flee_args=(2, -0.6, 8), soc_w=0.7),
               "block_relations": {"#minecraft:hoglin_repellents": T}},
    # --- bichos ---
    # La lepisma vive escondida en la piedra. Sale si rompen su escondite o si otra da la alarma; en
    # enjambre muerde, sola huye y se vuelve a esconder. No come (por ahora).
    "silverfish": {"entity": "minecraft:silverfish", "social": "colony", "perception": perception(8, 300, 12, 12, 8, 15),
                   "need_rates": rates(0, 0, 0), "default_relations": False,
                   "relations": {"minecraft:player": T},
                   "actions": [idle, wander(False, 0.3), flee(2.5, -0.5, 8), rest]},
}
# Ritmo de hambre de los depredadores (multiplica el base de unos 40 minutos hasta urgente). Lo que
# quita cada presa lo calcula el motor segun el tamano de presa y cazador:
# - Lobo 1,5: una oveja le llena; un conejo es poco y no se reparte.
# - Zorro, gato y ocelote 1,5: necesitan dos o tres presas pequenas por comida.
# - Delfin 1,2: come muchos peces pequenos, varios por comida, y caza en grupo.
# - Oso polar 0,6: gran reserva de grasa, aguanta mucho sin comer.

# --- Instinto de peligro según el entorno natural ---
# Cuanta más presión de depredadores hay donde vive una especie, más fuerte huye y más tiempo
# recuerda el peligro. "ninguna": vive donde nada la caza (o está en la cima): no reconoce amenazas
# por sí sola, solo teme lo que la golpea, y lo olvida pronto.
INSTINCT_LEVELS = {
    "alta":    {"flee_weight": 3.5, "half_life": 30},
    "media":   {"flee_weight": 3.0, "half_life": 25},
    "baja":    {"flee_weight": 2.0, "half_life": 20},
    "ninguna": {"flee_weight": 1.2, "half_life": 8, "default_relations": False},
}
INSTINCT = {
    "sheep": "media",        # llanuras: lobos cerca
    "cow": "media",          # llanuras y bosques
    "mooshroom": "ninguna",  # islas de setas: ni monstruos ni depredadores
    "horse": "alta",         # llanuras y sabanas abiertas: presa que vive de correr
    "donkey": "media",       # más tranquilo y testarudo que el caballo
    "mule": "media",
    "llama": "baja",         # montañas: se defiende escupiendo en vez de huir
    "trader_llama": "baja",  # viaja con el comerciante
    "pig": "media",
    "chicken": "alta",       # presa de casi todos
    "rabbit": "alta",        # presa de casi todos
    "panda": "baja",         # selva de bambú: casi sin depredadores
    "turtle": "baja",        # playa: de adulta casi nadie la caza
    "wolf": "baja",          # depredador de la taiga
    "fox": "media",          # taiga: lo cazan los lobos
    "cat": "media",          # pueblos: acostumbrado a los aldeanos, no a los jugadores
    "ocelot": "alta",        # selva: muy esquivo
    "polar_bear": "ninguna", # cima de la cadena en la nieve
    "cod": "alta",           # océano abierto: presa de casi todos
    "salmon": "alta",
    "tropical_fish": "alta",
    "pufferfish": "baja",    # se defiende hinchándose
    "dolphin": "baja",       # cazador en grupo; solo teme a los guardianes
    "parrot": "alta",        # selva: lo cazan gatos y ocelotes
    "goat": "media",         # montañas con lobos
    "camel": "baja",         # desierto: casi sin depredadores
    "armadillo": "alta",     # sabana: presa de muchos, aunque se defiende enrollándose
    "sniffer": "ninguna",    # enorme: nada lo caza
    "frog": "media",         # pantano
    "tadpole": "alta",
    "axolotl": "baja",       # cuevas frondosas: cazador, se defiende haciéndose el muerto
    "nautilus": "media",
    "allay": "ninguna",      # criatura mágica, sin depredadores
    "bat": "alta",           # cuevas: lo cazan gatos y ocelotes al salir
    "bee": "baja",           # colonia que se defiende picando
    "squid": "alta",         # océano: lo cazan delfines y ajolotes
    "glow_squid": "media",   # aguas profundas y oscuras: menos depredadores
    "strider": "baja",       # lagos de lava: casi nadie le caza
    "hoglin": "baja",        # bosque carmesi: solo los piglins cazan a sus crias
    "silverfish": "media",   # bicho pequeno, se defiende en enjambre
}

def apply_instinct(name, obj):
    level = INSTINCT_LEVELS[INSTINCT[name]]
    # El instinto marca cuanto dura el miedo, no el resto de recuerdos (presas, los suyos...).
    obj["perception"]["threat_half_life"] = level["half_life"]
    if "default_relations" in level:
        obj["default_relations"] = level["default_relations"]
    hunts = any(a["id"] == "quickening:hunt" for a in obj["actions"])
    if INSTINCT[name] == "ninguna" and hunts:
        # Un depredador en la cima no huye: si le atacan, se defiende con su IA de Minecraft.
        obj["actions"] = [a for a in obj["actions"] if a["id"] != "quickening:flee"]
    for a in obj["actions"]:
        if a["id"] == "quickening:flee":
            a["weight"] = level["flee_weight"]
    return obj

def drop_drinking(obj):
    """Sin sed (animales que viven en el agua): ni beber ni buscar agua."""
    if obj["need_rates"].get("quickening:thirst", 1) == 0:
        obj["actions"] = [a for a in obj["actions"] if a["id"] != "quickening:drink"
                          and not any(c.get("input", {}).get("kind") == "quickening:water" for c in a.get("considerations", []))]
        br = obj.get("block_relations", {})
        br.pop("minecraft:water", None)
        if not br:
            obj.pop("block_relations", None)
    return obj

# --- Movimiento (motor 0.17.0, docs/json-movimiento-vision.md) ---
# giro andando y corriendo (grados/s), aceleracion, gira parado (1/0), de espaldas, max. recular,
# separacion. Solo cuenta en los de tierra; los que nadan o vuelan siguen con la navegacion de
# Minecraft hasta que el motor tenga nado y vuelo.
def loco(turn, sprint, accel, pivot, back=0.0, back_max=0, sep=0.4):
    return {"turn_rate": turn, "turn_rate_sprint": sprint, "acceleration": accel, "pivot_when_stopped": pivot,
            "strafe_speed": 0, "backward_speed": back, "backward_max_distance": back_max, "separation": sep}

LOCOMOTION = {
    # Muy agiles: cambian de direccion casi en el sitio (el conejo y la rana, en pleno salto).
    "rabbit": loco(720, 540, 5, False, sep=0.3), "frog": loco(600, 400, 4, False, sep=0.3),
    "chicken": loco(600, 400, 4, False, sep=0.3), "silverfish": loco(720, 480, 5, False, sep=0.15),
    # Agiles: cazadores pequenos; reculan unos pasos encarando una amenaza.
    "fox": loco(400, 220, 3, False, 0.35, 3), "cat": loco(420, 240, 3, False, 0.35, 3),
    "ocelot": loco(420, 240, 3, False, 0.35, 3), "wolf": loco(360, 180, 2.5, False, 0.35, 3, 0.5),
    "armadillo": loco(360, 200, 2.5, False, 0.3, 2),
    # Normales.
    "sheep": loco(270, 120, 1.8, True, 0.3, 3, 0.5), "pig": loco(270, 120, 1.8, True, 0.3, 3),
    "goat": loco(300, 140, 2.2, True, 0.35, 3, 0.5), "panda": loco(220, 100, 1.2, True, 0.25, 2),
    # Lentos: se giran sobre si mismos antes de arrancar.
    "cow": loco(160, 70, 1.2, True, 0.3, 3, 0.5), "mooshroom": loco(160, 70, 1.2, True, 0.3, 3, 0.5),
    "llama": loco(180, 80, 1.4, True, 0.3, 3, 0.5), "trader_llama": loco(180, 80, 1.4, True, 0.3, 3, 0.5),
    "polar_bear": loco(180, 90, 1.5, True, 0.3, 3), "turtle": loco(120, 60, 0.8, True),
    "hoglin": loco(180, 80, 1.6, True, 0.3, 2, 0.5),
    # Muy lentos al girar: el caballo arranca rapido pero al galope traza curvas amplias.
    "horse": loco(140, 45, 1.4, True, 0.25, 2, 0.6), "donkey": loco(140, 50, 1.1, True, 0.25, 2, 0.5),
    "mule": loco(140, 50, 1.1, True, 0.25, 2, 0.5), "camel": loco(130, 50, 1.1, True, 0.2, 2, 0.6),
    "sniffer": loco(80, 30, 0.6, True, 0.2, 1, 0.6), "strider": loco(120, 50, 0.8, True, sep=0.5),
    "axolotl": loco(300, 160, 2.5, False, 0.3, 2),
    # Nadadores y voladores: aun usan la navegacion de Minecraft, pero quedan definidos para cuando
    # el motor tenga nado y vuelo 3D.
    "cod": loco(360, 240, 3, False, sep=0.3), "salmon": loco(360, 240, 3, False, sep=0.3),
    "tropical_fish": loco(400, 260, 3, False, sep=0.3), "pufferfish": loco(240, 120, 1.5, False),
    "tadpole": loco(400, 260, 3, False, sep=0.2), "squid": loco(200, 120, 1.5, False, sep=0.5),
    "glow_squid": loco(200, 120, 1.5, False), "dolphin": loco(300, 120, 2, False, sep=0.6),
    "nautilus": loco(120, 60, 0.8, False), "bat": loco(720, 540, 5, False, sep=0.3),
    "parrot": loco(540, 360, 4, False, sep=0.3), "bee": loco(600, 400, 4, False, sep=0.2),
    "allay": loco(540, 360, 4, False),
}
# el autor (4 de diciembre): el motor solo tiene un valor comun; cada especie de Wildlife pone el suyo.
assert set(LOCOMOTION) >= set(species), sorted(set(species) - set(LOCOMOTION))

# --- Vista con poca luz: 0 = solo ve lo iluminado, 1 = como de dia (por defecto 0,3) ---
NIGHT_VISION = {
    "cat": 0.9, "ocelot": 0.9, "fox": 0.8, "wolf": 0.75, "bat": 0.8, "glow_squid": 0.7, "frog": 0.6,
    "axolotl": 0.6, "silverfish": 0.6, "strider": 0.6, "nautilus": 0.6, "polar_bear": 0.5, "dolphin": 0.5,
    "hoglin": 0.5, "rabbit": 0.5, "armadillo": 0.5, "squid": 0.5, "allay": 0.5, "horse": 0.45, "goat": 0.45,
    "donkey": 0.4, "mule": 0.4, "turtle": 0.4, "cod": 0.4, "salmon": 0.4, "tropical_fish": 0.4,
    "pufferfish": 0.4, "tadpole": 0.4, "llama": 0.35, "trader_llama": 0.35, "camel": 0.35, "panda": 0.35,
    "sheep": 0.3, "cow": 0.3, "pig": 0.3, "sniffer": 0.3, "mooshroom": 0.25, "parrot": 0.2,
    "chicken": 0.15, "bee": 0.1,
}

# --- Preferencias de camino (solo los de tierra) ---
GRASS = {"blocks": {"minecraft:grass_block": 0}, "default": 0.3, "threats": 6}
WEEDS = {"blocks": {"minecraft:kelp": 0, "minecraft:kelp_plant": 0, "minecraft:seagrass": 0,
                    "minecraft:tall_seagrass": 0}, "default": 0.2, "threats": 8}
PATH_COSTS = {
    "sheep": GRASS, "cow": GRASS, "horse": GRASS, "donkey": GRASS, "mule": GRASS, "goat": GRASS,
    "llama": GRASS, "trader_llama": GRASS,
    "mooshroom": {"blocks": {"minecraft:mycelium": 0}, "default": 0.5},
    "pig": {"blocks": {"minecraft:mud": 0, "minecraft:grass_block": 0}, "default": 0.2, "threats": 5},
    "camel": {"blocks": {"#minecraft:sand": 0}, "default": 0.2},
    # Las presas pequenas prefieren ir a cubierto y lejos de lo que temen.
    "rabbit": {"open_sky": 0.5, "threats": 8}, "chicken": {"open_sky": 0.3, "threats": 8},
    "armadillo": {"open_sky": 0.3, "threats": 6},
    # Los cazadores pequenos se acercan por la vegetacion.
    "fox": {"open_sky": 0.4, "threats": 4}, "cat": {"open_sky": 0.3, "threats": 4},
    "ocelot": {"open_sky": 0.4, "threats": 5}, "wolf": {"threats": 4},
    "hoglin": {"blocks": {"#minecraft:nylium": 0}, "default": 0.5, "threats": 6},
    "silverfish": {"blocks": {"#minecraft:base_stone_overworld": 0}, "default": 0.3, "open_sky": 1},
    # Agua y aire en 3D (motor 0.21.0): "blocks" es el bloque por el que pasa el cuerpo.
    # Los peces pequenos van entre las algas (a cubierto) y lejos de lo que temen.
    "cod": WEEDS, "salmon": WEEDS, "tropical_fish": WEEDS, "tadpole": WEEDS,
    "squid": {"threats": 8}, "glow_squid": {"open_sky": 1, "threats": 6},  # el brillante, en lo hondo
    "axolotl": {"open_sky": 0.5, "threats": 4},  # cuevas frondosas
    "bat": {"open_sky": 0.5, "threats": 6},       # prefiere cuevas y techos
    "parrot": {"threats": 6},
}

# --- Ante una figura que ve pero no reconoce (de noche, de lejos) ---
# Las presas se ponen alerta y reculan si se acerca ("wary"); los cazadores van a mirar despacio
# ("investigate"); los que nada temen la ignoran. El peso es menor que el de huir, para que una
# amenaza reconocida gane siempre.
WARY = {"alta": 2.0, "media": 1.6, "baja": 1.1}
CURIOUS = {"wolf", "fox", "cat", "ocelot", "polar_bear", "dolphin", "axolotl"}
IGNORES_UNKNOWN = {"mooshroom", "sniffer", "bee", "allay", "silverfish"}

def unknown_reaction(name, obj):
    sight = obj["perception"]["sight"]
    if name in IGNORES_UNKNOWN:
        return obj
    if name in CURIOUS:
        obj["actions"].append({"id": "quickening:investigate", "weight": 1.1, "inertia": 0.5, "considerations": [
            C("figura sin reconocer", {"type": "stimulus", "kind": "quickening:unknown"}, logi(12, 0.2)),
            C("curioso", trait("curiosity"), lin(0.6, 0.4)),
            C("no acaba de mirar", cooldown("quickening:investigate", 20))]})
        return obj
    weight = WARY.get(INSTINCT[name], 1.1)
    obj["actions"].append(special("wary", weight,
        C("figura sin reconocer", {"type": "stimulus", "kind": "quickening:unknown"}, logi(12, 0.2)),
        C("a la vista", {"type": "proximity", "kind": "quickening:unknown", "range": sight}, poly(0.5)),
        C("miedo", trait("boldness"), lin(-0.4, 1)),
        C("no acaba de vigilar", cooldown("wary", 45)), inertia=0.6))
    return obj

def add_movement(name, obj):
    if name in LOCOMOTION:
        obj["locomotion"] = LOCOMOTION[name]
    if name in NIGHT_VISION:
        obj["vision"] = {"night_vision": NIGHT_VISION[name]}
    if name in PATH_COSTS:
        obj["path_costs"] = PATH_COSTS[name]
    return obj

# --- Formas de escapar y de ir en grupo (R2, con las rutas y giros del motor) ---
# Presas agiles: huyen en zigzag. Cuadrupedos que no viven de correr: reculan encarando la amenaza y
# solo corren si se acerca mucho. Caballos, burros, mulas y los que nadan o vuelan: huida normal.
ZIGZAG = {"rabbit", "chicken", "frog", "silverfish"}
# Peces y calamares: huida a quiebros en 3D, avisando al banco (R4).
DART = {"cod", "salmon", "tropical_fish", "tadpole", "squid", "glow_squid"}
RETREAT = {"cow", "mooshroom", "sheep", "pig", "goat", "llama", "trader_llama", "panda", "hoglin", "polar_bear",
           # 0.31.0: los caballos huyen con la huida larga de Wildlife (ver susto.json) en vez de la del motor.
           "horse", "donkey", "mule",
           "wolf", "fox", "cat", "ocelot", "camel", "sniffer", "turtle"}
# Rebanos que siguen al lider en fila suelta.
TRAIL = {"sheep", "cow", "mooshroom", "horse", "donkey", "mule", "llama", "trader_llama", "goat", "camel", "hoglin",
         # Bancos de peces y bandadas en 3D (R4).
         "cod", "salmon", "tropical_fish", "squid", "parrot", "dolphin"}

# Pasean a cubierto: de varios sitios al azar eligen el que mas les gusta segun path_costs (R4).
# El calamar tambien: el paseo del motor no le encuentra sitio y se quedaba quieto.
COVER = {"cod", "salmon", "tropical_fish", "tadpole", "squid", "glow_squid", "axolotl", "bat"}

# Depredadores que no malgastan energia (El autor, 6 de diciembre: los lobos corrian todo el rato):
# pasean y recorren al paso, siguen a la manada andando y en la caza solo corren el ultimo tramo.
PACED = {"wolf", "fox", "cat", "ocelot", "polar_bear"}
PACED_HUNT = {"wolf", "polar_bear"}  # zorro, gato y ocelote ya acechan despacio

def pace(name, obj):
    if name not in PACED:
        return obj
    swap = {"quickening:wander": W + "prowl", "quickening:explore": W + "roam", "quickening:follow_leader": W + "pack_follow"}
    if name in PACED_HUNT:
        swap["quickening:hunt"] = W + "chase"
    for a in obj["actions"]:
        if a["id"] in swap:
            a["id"] = swap[a["id"]]
    return obj

# --- Herbivoros que no malgastan energia (El autor, 7 de diciembre: las vacas no paraban de andar) ---
# Un rumiante pasa casi todo el dia quieto: de pie rumiando o mirando (loaf), pastando en el sitio y
# tumbado (bed_down). Solo anda para buscar pasto, beber, seguir al rebano o huir; el paseo sin
# motivo (stroll) es corto, al paso, y no se repite enseguida.
# especie: (peso de quedarse de pie, peso del paseo, segundos entre paseos, alcance del lider)
CALM_GRAZERS = {
    "cow": (0.6, 0.25, 60, 16), "mooshroom": (0.6, 0.25, 60, 16),
    "sheep": (0.5, 0.3, 40, 12), "goat": (0.45, 0.35, 30, 14), "pig": (0.5, 0.3, 40, 0),
    "horse": (0.5, 0.3, 40, 16), "donkey": (0.55, 0.25, 50, 14), "mule": (0.55, 0.25, 50, 14),
    "llama": (0.5, 0.3, 40, 14), "trader_llama": (0.5, 0.3, 40, 14),
    "camel": (0.6, 0.2, 60, 16), "sniffer": (0.6, 0.2, 60, 0), "hoglin": (0.4, 0.3, 30, 12),
}

def calm_grazer(name, obj):
    if name not in CALM_GRAZERS:
        return obj
    loaf_w, stroll_w, stroll_cd, trail = CALM_GRAZERS[name]
    # Copia: "idle" y "rest" son los mismos objetos en todas las especies.
    acts = obj["actions"] = copy.deepcopy(obj["actions"])
    for a in acts:
        if a["id"] == "quickening:wander":
            a["id"] = W + "stroll"
            a["weight"] = stroll_w
            a["considerations"].append(C("no acaba de pasear", cooldown("stroll", stroll_cd)))
        elif a["id"] in (W + "graze", W + "graze_gentle", W + "nibble"):
            # Pasta a ratos largos: empieza con algo de hambre y sigue hasta saciarse.
            a["inertia"] = 1.0
            a["considerations"][0] = C("hambre", need("hunger"), logi(8, 0.35))
        elif a["id"] == "quickening:rest":
            # Tumbarse a rumiar: con algo de cansancio (estar mucho de pie tambien cansa) y un buen rato.
            a["id"] = W + "bed_down"
            a["weight"] = 1.2
            a["inertia"] = 1.0
            a["considerations"] = [C("cansancio", need("fatigue"), logi(10, 0.25)), CALM]
        elif a["id"] == W + "trail_leader" and trail:
            for c in a["considerations"]:
                if c["input"].get("type") == "leader_far":
                    c["input"]["range"] = trail
    acts.append(special("loaf", loaf_w, CALM,
                        C("sin mucha hambre", need("hunger"), logi(-12, 0.5)),
                        C("sin mucha sed", need("thirst"), logi(-12, 0.6)),
                        C("nadie le ofrece comida", {"type": "tempted"}, "inverse"),
                        C("no acaba de estar", cooldown("loaf", 25)), inertia=0.3))
    return obj

def escape_style(name, obj):
    new_id = (W + "flee_zigzag" if name in ZIGZAG else W + "flee_dart" if name in DART
              else W + "retreat" if name in RETREAT else None)
    if new_id:
        for a in obj["actions"]:
            if a["id"] == "quickening:flee":
                a["id"] = new_id
                if new_id == W + "retreat":
                    # Recular sigue hasta perderla de vista: el "cerca" llega hasta su vista, para que no
                    # dude entre recular y pasear en el borde (R2).
                    for c in a["considerations"]:
                        if c["input"].get("type") == "proximity":
                            c["input"]["range"] = obj["perception"]["sight"]
    if name in COVER:
        for a in obj["actions"]:
            if a["id"] == "quickening:wander":
                a["id"] = W + "wander_cover"
    if name in TRAIL:
        obj["actions"].append(special("trail_leader", 0.7,
            C("lejos del lider", {"type": "leader_far", "range": 12}, poly(0.7)),
            C("sociable", trait("sociability"), lin(0.5, 0.5)), CALM, inertia=0.5))
    return obj

# --- El susto de un golpe (0.31.0, ver Fright.java) ---
# run: bloques que corre tras un golpe (los de su rebano, herd_run de eso). nervous: segundos que
# sigue nervioso despues. grudge: segundos que recuerda a quien le pego (si se le acerca, vuelve a
# correr). stand_ground: lo que planta cara a algo pequeno que se acerca despacio (0 nunca; con 0.4,
# el 40 % mas valiente).
def susto(run, nervous=(30, 50), grudge=180, herd_run=0.6, stand_ground=0.0):
    return {"run": run, "nervous": list(nervous), "grudge": grudge, "herd_run": herd_run, "stand_ground": stand_ground}

SUSTO = {
    "cow": susto(20, (30, 50), 180, stand_ground=0.3),     # la vaca valiente encara a un perro
    "mooshroom": susto(16, (25, 40), 120, stand_ground=0.3),
    "sheep": susto(24, (40, 60), 240, herd_run=0.8),          # la mas asustadiza: todo el rebano corre
    "pig": susto(18, (30, 45), 180),
    "goat": susto(18, (30, 45), 240, stand_ground=0.5),
    "llama": susto(16, (30, 45), 240, stand_ground=0.5),
    "trader_llama": susto(16, (30, 45), 240, stand_ground=0.5),
    "camel": susto(20, (30, 45), 180, herd_run=0.5),
    "horse": susto(32, (40, 60), 300, herd_run=0.8),         # vive de correr
    "donkey": susto(22, (30, 50), 240, stand_ground=0.3),    # testarudo: a veces no se va
    "mule": susto(24, (30, 50), 240, stand_ground=0.2),
    "panda": susto(10, (20, 30), 120, stand_ground=0.6),
    "turtle": susto(8, (20, 30), 60),
    "hoglin": susto(10, (20, 30), 120, stand_ground=0.8),
    "polar_bear": susto(10, (20, 30), 120, stand_ground=0.8),
    "wolf": susto(14, (20, 30), 120, stand_ground=0.7),
    "fox": susto(18, (30, 45), 180),
    "cat": susto(16, (30, 45), 180),
    "ocelot": susto(18, (30, 45), 180),
    "sniffer": susto(10, (20, 30), 120),
}
assert set(SUSTO) == RETREAT, set(SUSTO) ^ RETREAT
with open(d + '../susto.json', 'w', encoding='utf-8', newline='\n') as f:
    json.dump({"_comment": "Lo genera tools/generar_especies.py. Ver Fright.java.",
               **{"minecraft:" + k: v for k, v in sorted(SUSTO.items())}}, f, ensure_ascii=False, indent=2)
    f.write('\n')


# --- Lo que Minecraft decide fuera de su IA y se apaga (0.41.0, ver docs/json-vanilla-off.md) ---
# Los de Wildlife (quickening_wildlife:...) los cortan sus mixins; los demas, la API.
VANILLA_OFF = {
    "horse": {"horse_graze": "always", "rear_on_hit": "always"},
    "donkey": {"horse_graze": "always", "rear_on_hit": "always"},
    "mule": {"horse_graze": "always", "rear_on_hit": "always"},
    "camel": {"horse_graze": "always"},
    "fox": {"pick_up_loot": "always", W + "fox_wake": "always", W + "fox_clear_crouch": "always",
            W + "fox_eat_held": "always"},
    "panda": {"pick_up_loot": "always", W + "panda_worried_sit": "always", W + "panda_eat_held": "always"},
    "dolphin": {"pick_up_loot": "always"},
    "axolotl": {W + "axolotl_play_dead": "always"},
    "armadillo": {W + "armadillo_roll_on_hit": "always"},
    "cat": {W + "feline_speed_pose": "always"},
    "ocelot": {W + "feline_speed_pose": "always"},
}
# Callado mientras duerme, se esconde, se hace el muerto o acecha.
QUIET = ["quickening:sleep", W + "nap", W + "roost", W + "roost_high", W + "hide_in_stone", W + "play_dead", W + "stalk"]

def vanilla_off(name, obj):
    off = dict(VANILLA_OFF.get(name, {}))
    ids = {a["id"] for a in obj["actions"]}
    quiet = [a for a in QUIET if a in ids]
    if quiet:
        off["ambient_sound"] = quiet
    if off:
        obj["vanilla_off"] = off
    return obj

# --- Diferencias entre individuos (0.41.0, ver docs/json-stats.md) ---
# Cada caracteristica: (variacion natural, mejora maxima criando, variacion a menos si no es la misma). Sin maximo, criando no pasa de lo natural.
def stats(**genes):
    return {g: dict(zip(("wild", "max", "low"), v)) if isinstance(v, tuple) else {"wild": v} for g, v in genes.items()}

EQUINE = stats(speed=(0.12, 0.30), stamina=(0.20, 0.60), health=(0.20, 0.60), jump=(0.15, 0.35))
LLAMA = stats(speed=(0.12, 0.30), stamina=(0.20, 0.60), health=(0.20, 0.60), strength=(0.10, 0.30))
FARM = stats(speed=(0.10, 0.20), stamina=(0.20, 0.40), health=(0.20, 0.60))
HUNTER = stats(speed=(0.10, 0.25), health=(0.20, 0.50), strength=(0.15, 0.45))
STATS = {
    "horse": stats(speed=(0.15, 0.45), stamina=(0.20, 0.60), health=(0.20, 0.60), jump=(0.15, 0.35)),
    "donkey": EQUINE, "mule": EQUINE, "llama": LLAMA, "trader_llama": LLAMA,
    "camel": stats(speed=(0.12, 0.30), stamina=(0.20, 0.60), health=(0.20, 0.60)),
    # Tamano: con 1,1 una vaca mide 0,99 de ancho; mas ya no cabria por un hueco de un bloque.
    "cow": {**FARM, **stats(milk=(0.50, 1.00), size=(0.10, 0.10, 0.20))}, "mooshroom": FARM, "sheep": FARM, "pig": FARM,
    "goat": {**FARM, **stats(strength=(0.10, 0.20))},
    "wolf": HUNTER, "fox": HUNTER, "cat": HUNTER, "ocelot": HUNTER, "polar_bear": HUNTER,
    "panda": HUNTER, "hoglin": HUNTER,
}
# El resto (pequenos, aves, peces...): poca variacion y sin mejora criando.
SMALL = stats(speed=0.08, health=0.15, strength=0.10)

# Machos y hembras (ver docs/json-razas.md).
SEXES = {
    "cow": {"male_share": 0.3,
            "male": {"genes": {"size": 0.4, "health": 0.5, "strength": 0.5},
                     "personality": {"boldness": 0.15, "aggression": 0.15}},
            "female": {"genes": {"size": -0.35}}},
}

def individual(name, obj):
    obj["stats"] = copy.deepcopy(STATS.get(name, SMALL))
    if name in SEXES:
        obj["sexes"] = copy.deepcopy(SEXES[name])
    return obj

# --- Razas (0.41.0, ver docs/json-razas.md) ---
# Los genes de aspecto de la vaca los lee CowCoat.java. build: corpulencia (la espera el modelo).
def cow_breed(biomes, genes, build, personality=None, **alleles):
    looks = {"extension": {"wild": 1}, "dilution": {"none": 1}, "fawn": {"none": 1}, "pattern": {"solid": 1}, "horns": {"horned": 1}}
    looks.update(alleles)
    return {"entity": "minecraft:cow", "weight": 1, "biomes": biomes, "genes": genes,
            **({"personality": personality} if personality else {}),
            "alleles": looks, "shape": {W + "build": build}}

PLAINS = {"minecraft:plains": 5, "minecraft:sunflower_plains": 5}
BREEDS = {
    "cow/angus": cow_breed({"#minecraft:is_taiga": 8, "#minecraft:spawns_cold_variant_farm_animals": 8},
        {"milk": -0.6, "health": 0.2}, 1.2, extension={"black": 0.93, "red": 0.07}, horns={"polled": 1}),
    "cow/hereford": cow_breed({**PLAINS, "minecraft:meadow": 8},
        {"milk": -0.5, "health": 0.4}, 1.2, extension={"red": 1}, pattern={"hereford": 1}, horns={"horned": 0.7, "polled": 0.3}),
    "cow/holstein": cow_breed({**PLAINS, "#minecraft:is_river": 8},
        {"milk": 0.8, "health": -0.3, "size": 0.1}, 0.8, extension={"black": 0.9, "red": 0.1}, pattern={"piebald": 1},
        horns={"horned": 0.95, "polled": 0.05}),
    "cow/jersey": cow_breed({"#minecraft:is_savanna": 8, "#minecraft:is_jungle": 8},
        {"milk": 0.5, "size": -0.35}, 0.6, personality={"curiosity": 0.1}, fawn={"fawn": 1}),
    "cow/charolais": cow_breed({"#minecraft:is_forest": 8},
        {"milk": -0.5, "health": 0.3, "speed": -0.3, "size": 0.35}, 1.5, extension={"red": 1}, dilution={"charolais": 1},
        horns={"horned": 0.7, "polled": 0.3}),
}
for name, obj in BREEDS.items():
    path = d + '../breed/' + name + '.json'
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)
        f.write('\n')

for name, obj in species.items():
    add_basics(name, obj)
    add_specials(name, obj)
    drop_drinking(obj)
    apply_instinct(name, obj)
    escape_style(name, obj)
    calm_grazer(name, obj)
    pace(name, obj)
    unknown_reaction(name, obj)
    add_movement(name, obj)
    vanilla_off(name, obj)
    individual(name, obj)
    with open(d + name + '.json', 'w', encoding='utf-8', newline='\n') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)
        f.write('\n')
print('ok', len(species), sorted(species))
