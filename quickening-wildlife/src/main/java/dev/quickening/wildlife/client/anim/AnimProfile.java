package dev.quickening.wildlife.client.anim;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.geckolib.animation.RawAnimation;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import dev.quickening.wildlife.anim.AnimSync;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Parametros de animacion de una especie, de {@code assets/<ns>/quickening/animation/<especie>.json}:
 * que hueso es cada cosa, limites, muelles, zancadas y nombres de los clips. Los valores que falten
 * toman el de la vaca.
 */
public final class AnimProfile {
    public record Gait(String clip, float from, float to, float stride, float length) {}

    // Huesos
    public String head = "head", body = "body", tail;
    /** Hueso del cuello, padre de la cabeza (null: el modelo no tiene), y la parte del giro de mirar que hace el. */
    public String neck;
    public float neckShare = 0.5f;
    public String[] eyelids = {"right_eyelid", "left_eyelid"};
    public String[] pupils = {"right_pupil", "left_pupil"};
    public String[] ears = {"right_ear", "left_ear"};
    /** delante derecha, delante izquierda, detras derecha, detras izquierda */
    public String[] legs = {"right_front_leg", "left_front_leg", "right_hind_leg", "left_hind_leg"};
    /** Tramo de abajo de cada pata (rodilla, 0.31.0): {@code <pata>_lower}; si el modelo no lo tiene, la pata es de una pieza. */
    public String[] legsLower = lowerOf(legs);
    /** Limites de la rodilla en grados: lo que se dobla como mucho (carpo delante, corvejon detras) y lo que se pasa de recta. */
    public float kneeMaxFlex = 155f, kneeMaxOver = 5f;
    /** Mandibula (hueso jaw, 0.31.0): lo que abre con el sonido de ambiente y sus limites duros (grados). */
    public float jawVocal = 20f, jawMaxOpen = 28f, jawMaxSide = 8f;
    /** Lo que abre al escupir (llamas, 0.39.0; 0 si no escupe). Va dentro de {@link #jawMaxOpen}. */
    public float jawSpit = 0f;
    /** Gestos (llama, 0.41.0), en grados: orejas pegadas atras, nariz arriba al avisar, labio colgando. */
    public float gestureEarPin = 0f, gestureNoseUp = 0f, gestureLip = 0f;

    // Mirar
    public float lookMaxYaw = 55, lookMaxPitchUp = 25, lookMaxPitchDown = 40, lookStiffness = 70, lookDamping = 18;
    /** Fijaciones: la mirada se queda quieta entre hold_min y hold_max s y solo cambia si el objetivo se aleja mas de dead_zone grados (o de shift grados, al momento). */
    public float lookDeadZone = 6, lookHoldMin = 1, lookHoldMax = 4, lookShift = 30, lookFilter = 0.25f, lookAlertHold = 0.5f;
    public float pupilLead = 0.6f, earTurn = 10;
    /**
     * Pupilas, por todo el blanco del ojo (2x2): mirando al frente quedan centradas en horizontal
     * (center_x pixeles hacia la nariz desde su sitio en el modelo, que es la esquina de abajo y de
     * fuera) y abajo; se mueven range_x a cada lado y hasta range_y hacia arriba. Llegan al tope
     * cuando lo que miran esta a saturate grados de donde apunta la cabeza.
     */
    public float pupilRangeX = 0.5f, pupilRangeY = 1f, pupilCenterX = 0.5f, pupilSaturate = 20;
    /**
     * Parpado: en reposo tapa la fila de arriba del ojo. Se abre (encoge y sube) cuando la pupila
     * sube y en alerta (alert_open por nivel 2 y 3); mirando abajo cae droop pixeles. raise: lo que
     * sube el borde de arriba con el ojo abierto del todo.
     */
    public float lidRaise = 0.15f, lidDroop = 0.3f, lidAlert2 = 0.5f, lidAlert3 = 1f;
    /** Alto del ojo (pixeles) y cuanto tapa el parpado en reposo (la vaca: 2 y 1; la oveja y el cerdo, ojo de 1). */
    public float eyeHeight = 2, lidRest = 1;
    /** Lo que los ojos alcanzan mas alla del giro maximo de la cabeza (grados). */
    public float eyeReach = 12;
    // Parpadeo
    public float blinkMin = 2, blinkMax = 8, blinkDuration = 0.18f, blinkAlertFactor = 0.45f, restingClosed = 0.35f;
    // Terreno
    public float terrainMaxPitch = 22, terrainMaxRoll = 12, legUp = 4, legDown = 1.5f, terrainPivotY = 12;
    public float terrainStiffness = 60, terrainDamping = 14;
    /**
     * Subir un escalon andando (el servidor la sube de golpe con STEP_HEIGHT 1): el dibujo se queda
     * abajo y sube con este muelle (unos 0,6 s, una zancada). Se nota si sube mas deprisa que
     * {@code climbMinSpeed} bloques/s pisando el suelo. Las patas de delante miran el suelo
     * {@code climbLookAhead} bloques por delante al andar: suben antes que el cuerpo.
     */
    public float climbStiffness = 40, climbDamping = 12.5f, climbMinSpeed = 3f, climbLookAhead = 0.45f;
    // Inclinacion
    public float leanTurn = 0.035f, leanMaxRoll = 8, leanAccel = 3, leanMaxPitch = 5, leanStiffness = 45, leanDamping = 11;
    // Giro: el cuerpo se dibuja girando a su ritmo (la cabeza va delante); parada, gira a pasos.
    public float turnRate = 160, turnRateSprint = 70, turnMaxLag = 70, turnEase = 6;
    /** Parada, el cuerpo solo gira si lo que mira se sale del alcance de cabeza y ojos durante este rato (s), o si se queda mas de far_lag grados por detras del de Minecraft. */
    public float turnAfter = 1.2f, turnFarLag = 100;
    public float pivotRate = 0.4f, pivotDeadZone = 4, stepTime = 0.36f, stepLiftFront = 2.2f, stepLiftHind = 1.4f;
    public float stepMaxShift = 3.5f, legLength = 12, strideBias = 0.35f, pivotLean = 2.5f;
    /**
     * Recular y paso de lado: escala de la zancada y de la altura del paso respecto a ir hacia
     * delante (la frecuencia sube para no patinar); reculando, el cuerpo se echa atras lean grados y
     * la cabeza baja head grados.
     */
    public float backwardStride = 0.33f, backwardLift = 0.35f, lateralStride = 0.5f, lateralLift = 0.5f;
    public float backwardLean = 3f, backwardHead = 8f;
    // Orejas
    public float earStiffness = 160, earDamping = 22, earInertia = 0.05f, flickMin = 3, flickMax = 9;
    /** Empujon de la sacudida de una oreja (radianes por segundo). */
    public float flickKick = 2;
    /**
     * Limites duros de las orejas respecto a su pose de reposo (grados, en cada eje): hacia fuera,
     * atras o adelante hasta {@code earMaxOut}; hacia la cabeza solo {@code earMaxIn} (casi nada: la
     * oreja nunca se mete en la cabeza). Se aplican a la suma de clip y movimiento procedural.
     */
    public float earMaxOut = 16, earMaxIn = 1.5f;
    /**
     * Cola (huesos de la raiz a la punta; sin huesos, nada). Angulos en grados, hacia atras/arriba
     * (lift) y hacia la derecha (side); cada tramo lleva su parte (weights) del angulo total.
     * hang: reposo; alert_lift y fear_lift: con alerta y con miedo; speed_lift por bloque/s hasta
     * speed_max; accel_lift por bloque/s2; turn: lo que se queda fuera al girar (por grado/s).
     * sway y sway_rate: vaiven; swat: latigazo de espantar moscas cada swat_min-swat_max s, de
     * swat_time s, que levanta swat_lift; shiver_chance: probabilidad de temblor de la piel con el.
     * soft: lo que se ablanda el muelle de cada tramo hacia la punta. Limites duros, por tramo y sobre
     * todo lo sumado: lift_min..lift_max y +-side_max (respecto al reposo). side_axis: "z" (cola que
     * cuelga) o "y" (cola levantada). lift_sign: signo del giro en X que la levanta.
     */
    public String[] tailBones = new String[0];
    public float[] tailWeights = {1f, 0.45f, 0.3f};
    public float tailHang = 0, tailAlertLift = 10, tailFearLift = 35, tailSpeedLift = 6, tailSpeedMax = 40, tailAccelLift = 1.5f;
    public float tailTurn = 0.08f, tailSideMax = 30, tailSway = 4, tailSwayRate = 0.25f, tailLieLift = 0;
    public float tailSwat = 40, tailSwatMin = 4, tailSwatMax = 12, tailSwatTime = 0.7f, tailSwatLift = 8, tailShiverChance = 0.35f;
    public float tailStiffness = 90, tailDamping = 9, tailSoft = 0.8f;
    public float tailLiftMin = -2, tailLiftMax = 70, tailSideLimit = 40, tailLiftSign = -1;
    public boolean tailSideY;
    /**
     * Cola libre (0.40.0): de la base a la punta cuelga como pendulos encadenados. gravity (1/s2: lo
     * rapido que vuelve a colgar), free_damping, drag_max (grados hacia atras con el aire a toda
     * velocidad; drag_speed: bloques/s para llegar a ~63%), inertia (por bloque/s2 al arrancar o
     * frenar), turn_push (por grado/s al girar), flutter y flutter_rate (ondeo al correr, grados y
     * Hz), joint (giro maximo entre tramos) y single_free (cola de una pieza: parte libre).
     */
    public float tailGravity = 30f, tailFreeDamping = 3.2f, tailDragMax = 45f, tailDragSpeed = 5f, tailInertia = 0.03f;
    public float tailTurnPush = 0.12f, tailFlutter = 8f, tailFlutterRate = 2.2f, tailJoint = 35f, tailSingleFree = 0.5f;
    /**
     * Crin (caballos): tramos de la raiz a la punta que se van de lado (giro en Y) con la inercia
     * del giro (turn, por grado/s, hasta turn_max), botan con la marcha (bounce, por bloque/s hasta
     * bounce_max) y vuelven con un muelle (stiffness, damping; soft: mas blando hacia la punta).
     * Limite duro: +-side_max grados.
     */
    public String[] maneBones = new String[0];
    public float maneTurn = 0.06f, maneTurnMax = 14, maneBounce = 2.5f, maneBounceMax = 9, maneStiffness = 70;
    public float maneDamping = 7, maneSoft = 0.6f, maneSideLimit = 16;
    /** Encabritarse: grados que gira el modelo sobre las patas de atras con el encabritado entero (0: no se encabrita). */
    public float rearAngle = 0f;
    /** Escala del modelo (el burro y la mula de Minecraft son un caballo escalado). */
    public float modelScale = 1f;
    /** Pupilas en los lados de la cabeza (caballos): se mueven en Z, adelante y atras, en vez de en X. */
    public boolean pupilSide;
    /** Con pupilas a los lados, lo que pueden ir hacia delante (negativo) y hacia atras desde su sitio (pixeles). */
    public float pupilMin = Float.NEGATIVE_INFINITY, pupilMax = Float.POSITIVE_INFINITY;
    // Respiracion
    public float breathRest = 0.28f, breathRun = 0.9f, breathAmount = 0.015f;
    // Golpe
    public float flinchStiffness = 140, flinchDamping = 9, flinchDrop = 1.2f, flinchHead = 14;
    // LOD
    public float lodFull = 24, lodMedium = 48;
    // Locomocion
    public List<Gait> gaits = new ArrayList<>(List.of(
            new Gait("walk", 0.15f, 3.2f, 1.23f, 1.0f),
            new Gait("trot", 3.2f, 4.6f, 1.9f, 0.7f),
            new Gait("gallop", 4.6f, 99f, 3.3f, 0.55f)));
    public float gaitHysteresis = 0.3f;
    /**
     * Torpeza de las crias (0 = como la adulta). amount es la de una recien nacida y grown la de
     * una a punto de crecer; entre medias baja con la edad. El resto escala con ella.
     */
    public float clumsy = 0, clumsyGrown = 0;
    /** Postura: patas abiertas hacia fuera (grados). */
    public float clumsySplay = 4;
    /** Pasos irregulares: ruido en el ritmo (fraccion), en la zancada de cada pata (fraccion) y en su altura (pixeles). */
    public float clumsyRhythm = 0.2f, clumsyStride = 0.3f, clumsyLift = 0.5f;
    /** Tambaleo lateral al andar y de pie (grados). */
    public float clumsyWobble = 4, clumsyWobbleIdle = 1;
    /** Tropezones al andar: cada min-max s; bajada del cuerpo (px), cabeceo (grados) y lo que se dobla la pata (grados). */
    public float stumbleMin = 4, stumbleMax = 12, stumbleDrop = 1.2f, stumblePitch = 8, stumbleKnee = 30;
    /** Carrera: botes (px) en trote y galope; cabriolas cada min-max s, con salto (px), cabeceo y coz (grados). */
    public float clumsyHop = 1.2f, caperMin = 2.5f, caperMax = 7, caperJump = 2.5f, caperPitch = 14, caperKick = 40;
    /** Giros: se pasa del angulo (grados) y luego corrige; los pasos son mas cortos y rapidos (fraccion). */
    public float clumsyOvershoot = 20, clumsyQuickSteps = 0.35f;
    /** Mirada: lo que se afloja el muelle de la cabeza y se acortan las fijaciones (fracciones). */
    public float clumsyLookLoose = 0.55f, clumsyHoldShort = 0.5f;
    /** Tumbarse de golpe (velocidad extra del clip) y probabilidad de fallar el primer intento de levantarse. */
    public float clumsyLieRate = 1.6f, clumsyGetUpFail = 0.7f;
    /** Patas temblando al quedarse de pie (s y grados) y equilibrio: lo que se pasa al ladearse (fraccion). */
    public float clumsyShakyTime = 1.6f, clumsyShaky = 3, clumsyBalance = 0.5f;
    /** Subir escalones siendo cria: lo que se agacha al coger impulso (px), lo que baja la cabeza y patean las patas de atras (grados). */
    public float climbCrouch, climbHead, climbKick;
    /** Lo que bota el cuerpo al dejarse caer para tumbarse (fraccion). */
    public float clumsyThud = 1;
    /** Lo que duran los clips de tumbarse y levantarse (s). */
    public float lieDownTime = 2f, getUpTime = 1.6f;
    /** Lo que duran los clips de dormirse y despertar, entre tumbado y dormido (s; 0: no tiene, cambia sin mas). */
    public float fallAsleepTime = 0, wakeTime = 0;
    public final Map<String, String> clips = new HashMap<>();
    /** Animaciones ya montadas de cada papel ({@link CreatureAnimatable}). */
    final Map<String, RawAnimation> raw = new ConcurrentHashMap<>();
    /**
     * Un perfil por edad (y por sexo) para los modelos que crecen poco a poco con la misma geometria
     * (bloque {@code ages}): distancias y zancadas al tamano de sus patas y los clips de su edad. Vacio
     * si la cria es un modelo aparte.
     */
    private AnimProfile[] ages = new AnimProfile[0];
    /** Si es uno de los de {@link #ages}. */
    private boolean aged;

    public String clip(String role) {
        return clips.getOrDefault(role, role);
    }

    /** Nombre del disparo de una animacion suelta: cada edad tiene los suyos. */
    public String trigger(String role) {
        return aged ? clip(role) : role;
    }

    /** Si cada edad tiene sus propias animaciones. */
    boolean aged() {
        return aged;
    }

    /** El perfil de esta edad (de 0 a {@link AnimSync#GROWN}), o este mismo si no cambia con ella. */
    public AnimProfile at(int growth, boolean male) {
        if (ages.length == 0) return this;
        return ages[Math.clamp(growth, 0, AnimSync.GROWN) * 2 + (male ? 1 : 0)];
    }

    /** Todos los de {@link #at}, o solo este. */
    List<AnimProfile> variants() {
        return ages.length == 0 ? List.of(this) : List.of(ages);
    }

    /** Lee el perfil; si no existe o esta mal, devuelve los valores de la vaca. */
    public static AnimProfile load(ResourceManager manager, Identifier id) {
        AnimProfile p = new AnimProfile();
        try (Reader reader = manager.openAsReader(id)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            p.read(json);
            JsonObject ages = obj(json, "ages");
            if (ages != null) p.readAges(json, ages);
        } catch (Exception e) {
            QuickeningWildlifeMod.LOGGER.error("No se pudo leer el perfil de animacion {}", id, e);
        }
        return p;
    }

    /**
     * Los clips llevan la edad en el nombre: {@code <clip>_g01}, {@code _g03}... hasta {@code _g15}, y
     * cada edad par usa los de la siguiente. {@code male_clips}: los que el macho, desde la edad
     * {@code male_from}, tiene propios ({@code <clip>_m13}, {@code _m15}).
     */
    private void readAges(JsonObject json, JsonObject o) {
        float newborn = f(o, "leg", 1), power = f(o, "leg_power", 1);
        int maleFrom = (int) f(o, "male_from", 99);
        List<String> male = List.of(strs(o, "male_clips", new String[0]));
        AnimProfile[] list = new AnimProfile[(AnimSync.GROWN + 1) * 2];
        for (int i = 0; i < list.length; i++) {
            int growth = i / 2, level = growth | 1;
            AnimProfile p = new AnimProfile();
            p.read(json);
            p.aged = true;
            p.scaleLegs(newborn + (1 - newborn) * (float) Math.pow(growth / (double) AnimSync.GROWN, power));
            if (growth == AnimSync.GROWN) p.clumsy = p.clumsyGrown = 0;
            for (JsonElement clip : o.getAsJsonArray("clips")) {
                String name = clip.getAsString();
                boolean own = i % 2 == 1 && growth >= maleFrom && male.contains(name);
                p.clips.put(name, name + (own ? "_m" : "_g") + (level < 10 ? "0" : "") + level);
            }
            list[i] = p;
        }
        ages = list;
    }

    /** Pasa a patas {@code k} veces mas cortas todo lo que va con ellas. */
    private void scaleLegs(float k) {
        stepLiftFront *= k;
        stepLiftHind *= k;
        stepMaxShift *= k;
        legLength *= k;
        legUp *= k;
        legDown *= k;
        terrainPivotY *= k;
        flinchDrop *= k;
        List<Gait> list = new ArrayList<>();
        for (Gait g : gaits) list.add(new Gait(g.clip(), g.from(), g.to(), g.stride() * k, g.length()));
        gaits = list;
    }

    private void read(JsonObject o) {
        JsonObject b = obj(o, "bones");
        if (b != null) {
            head = str(b, "head", head);
            neck = str(b, "neck", neck);
            body = str(b, "body", body);
            tail = str(b, "tail", tail);
            eyelids = strs(b, "eyelids", eyelids);
            pupils = strs(b, "pupils", pupils);
            ears = strs(b, "ears", ears);
            legs = strs(b, "legs", legs);
            legsLower = lowerOf(legs);
        }
        JsonObject l = obj(o, "look");
        if (l != null) {
            lookMaxYaw = f(l, "max_yaw", lookMaxYaw);
            lookMaxPitchUp = f(l, "max_pitch_up", lookMaxPitchUp);
            lookMaxPitchDown = f(l, "max_pitch_down", lookMaxPitchDown);
            lookStiffness = f(l, "stiffness", lookStiffness);
            lookDamping = f(l, "damping", lookDamping);
            pupilLead = f(l, "pupil_lead", pupilLead);
            pupilRangeX = f(l, "pupil_range_x", pupilRangeX);
            pupilRangeY = f(l, "pupil_range_y", pupilRangeY);
            pupilCenterX = f(l, "pupil_center_x", pupilCenterX);
            pupilSaturate = f(l, "pupil_saturate", pupilSaturate);
            eyeReach = f(l, "eye_reach", eyeReach);
            earTurn = f(l, "ear_turn", earTurn);
            lookDeadZone = f(l, "dead_zone", lookDeadZone);
            lookHoldMin = f(l, "hold_min", lookHoldMin);
            lookHoldMax = f(l, "hold_max", lookHoldMax);
            lookShift = f(l, "shift", lookShift);
            lookFilter = f(l, "filter", lookFilter);
            lookAlertHold = f(l, "alert_hold_factor", lookAlertHold);
        }
        JsonObject tu = obj(o, "turn");
        if (tu != null) {
            turnRate = f(tu, "rate", turnRate);
            turnRateSprint = f(tu, "rate_sprint", turnRateSprint);
            turnMaxLag = f(tu, "max_lag", turnMaxLag);
            turnEase = f(tu, "ease", turnEase);
            turnAfter = f(tu, "turn_after", turnAfter);
            turnFarLag = f(tu, "far_lag", turnFarLag);
            pivotRate = f(tu, "pivot_rate", pivotRate);
            pivotDeadZone = f(tu, "pivot_dead_zone", pivotDeadZone);
            stepTime = f(tu, "step_time", stepTime);
            stepLiftFront = f(tu, "step_lift_front", stepLiftFront);
            stepLiftHind = f(tu, "step_lift_hind", stepLiftHind);
            stepMaxShift = f(tu, "step_max_shift", stepMaxShift);
            legLength = f(tu, "leg_length", legLength);
            strideBias = f(tu, "stride_bias", strideBias);
            pivotLean = f(tu, "pivot_lean", pivotLean);
        }
        JsonObject rv = obj(o, "reverse");
        if (rv != null) {
            backwardStride = f(rv, "backward_stride", backwardStride);
            backwardLift = f(rv, "backward_lift", backwardLift);
            lateralStride = f(rv, "lateral_stride", lateralStride);
            lateralLift = f(rv, "lateral_lift", lateralLift);
            backwardLean = f(rv, "backward_lean", backwardLean);
            backwardHead = f(rv, "backward_head", backwardHead);
        }
        JsonObject bl = obj(o, "blink");
        if (bl != null) {
            lidRaise = f(bl, "lid_raise", lidRaise);
            eyeHeight = f(bl, "eye_height", eyeHeight);
            lidRest = f(bl, "lid_rest", lidRest);
            lidDroop = f(bl, "lid_droop", lidDroop);
            lidAlert2 = f(bl, "lid_open_alert", lidAlert2);
            lidAlert3 = f(bl, "lid_open_startle", lidAlert3);
            blinkMin = f(bl, "min_interval", blinkMin);
            blinkMax = f(bl, "max_interval", blinkMax);
            blinkDuration = f(bl, "duration", blinkDuration);
            blinkAlertFactor = f(bl, "alert_interval_factor", blinkAlertFactor);
            restingClosed = f(bl, "resting_closed", restingClosed);
        }
        JsonObject jw = obj(o, "jaw");
        if (jw != null) {
            jawVocal = f(jw, "vocal", jawVocal);
            jawMaxOpen = f(jw, "max_open", jawMaxOpen);
            jawMaxSide = f(jw, "max_side", jawMaxSide);
            jawSpit = f(jw, "spit", jawSpit);
        }
        JsonObject ge = obj(o, "gesture");
        if (ge != null) {
            gestureEarPin = f(ge, "ear_pin", gestureEarPin);
            gestureNoseUp = f(ge, "nose_up", gestureNoseUp);
            gestureLip = f(ge, "lip", gestureLip);
        }
        JsonObject t = obj(o, "terrain");
        if (t != null) {
            terrainMaxPitch = f(t, "max_pitch", terrainMaxPitch);
            terrainMaxRoll = f(t, "max_roll", terrainMaxRoll);
            legUp = f(t, "leg_up", legUp);
            legDown = f(t, "leg_down", legDown);
            terrainPivotY = f(t, "pivot_y", terrainPivotY);
            terrainStiffness = f(t, "stiffness", terrainStiffness);
            terrainDamping = f(t, "damping", terrainDamping);
        }
        JsonObject cl2 = obj(o, "climb");
        if (cl2 != null) {
            climbStiffness = f(cl2, "stiffness", climbStiffness);
            climbDamping = f(cl2, "damping", climbDamping);
            climbMinSpeed = f(cl2, "min_speed", climbMinSpeed);
            climbLookAhead = f(cl2, "look_ahead", climbLookAhead);
        }
        JsonObject le = obj(o, "lean");
        if (le != null) {
            leanTurn = f(le, "turn", leanTurn);
            leanMaxRoll = f(le, "max_roll", leanMaxRoll);
            leanAccel = f(le, "accel", leanAccel);
            leanMaxPitch = f(le, "max_pitch", leanMaxPitch);
            leanStiffness = f(le, "stiffness", leanStiffness);
            leanDamping = f(le, "damping", leanDamping);
        }
        JsonObject e = obj(o, "ears");
        if (e != null) {
            earStiffness = f(e, "stiffness", earStiffness);
            earDamping = f(e, "damping", earDamping);
            earInertia = f(e, "inertia", earInertia);
            flickMin = f(e, "flick_min_interval", flickMin);
            flickMax = f(e, "flick_max_interval", flickMax);
            flickKick = f(e, "flick_kick", flickKick);
            earMaxOut = f(e, "max_out", earMaxOut);
            earMaxIn = f(e, "max_in", earMaxIn);
        }
        JsonObject ta = obj(o, "tail");
        if (ta != null) {
            tailBones = strs(ta, "bones", tailBones);
            if (ta.has("weights") && ta.get("weights").isJsonArray()) {
                JsonArray a = ta.getAsJsonArray("weights");
                tailWeights = new float[Math.max(1, a.size())];
                for (int i = 0; i < a.size(); i++) tailWeights[i] = a.get(i).getAsFloat();
            }
            tailHang = f(ta, "hang", tailHang);
            tailAlertLift = f(ta, "alert_lift", tailAlertLift);
            tailFearLift = f(ta, "fear_lift", tailFearLift);
            tailSpeedLift = f(ta, "speed_lift", tailSpeedLift);
            tailSpeedMax = f(ta, "speed_max", tailSpeedMax);
            tailAccelLift = f(ta, "accel_lift", tailAccelLift);
            tailTurn = f(ta, "turn", tailTurn);
            tailSideMax = f(ta, "turn_max", tailSideMax);
            tailSway = f(ta, "sway", tailSway);
            tailSwayRate = f(ta, "sway_rate", tailSwayRate);
            tailLieLift = f(ta, "lie_lift", tailLieLift);
            tailSwat = f(ta, "swat", tailSwat);
            tailSwatMin = f(ta, "swat_min", tailSwatMin);
            tailSwatMax = f(ta, "swat_max", tailSwatMax);
            tailSwatTime = f(ta, "swat_time", tailSwatTime);
            tailSwatLift = f(ta, "swat_lift", tailSwatLift);
            tailShiverChance = f(ta, "shiver_chance", tailShiverChance);
            tailStiffness = f(ta, "stiffness", tailStiffness);
            tailDamping = f(ta, "damping", tailDamping);
            tailSoft = f(ta, "soft", tailSoft);
            tailLiftMin = f(ta, "lift_min", tailLiftMin);
            tailLiftMax = f(ta, "lift_max", tailLiftMax);
            tailSideLimit = f(ta, "side_max", tailSideLimit);
            tailLiftSign = f(ta, "lift_sign", tailLiftSign);
            tailSideY = "y".equals(str(ta, "side_axis", "z"));
            tailGravity = f(ta, "gravity", tailGravity);
            tailFreeDamping = f(ta, "free_damping", tailFreeDamping);
            tailDragMax = f(ta, "drag_max", tailDragMax);
            tailDragSpeed = f(ta, "drag_speed", tailDragSpeed);
            tailInertia = f(ta, "inertia", tailInertia);
            tailTurnPush = f(ta, "turn_push", tailTurnPush);
            tailFlutter = f(ta, "flutter", tailFlutter);
            tailFlutterRate = f(ta, "flutter_rate", tailFlutterRate);
            tailJoint = f(ta, "joint", tailJoint);
            tailSingleFree = f(ta, "single_free", tailSingleFree);
        }
        JsonObject mn = obj(o, "mane");
        if (mn != null) {
            maneBones = strs(mn, "bones", maneBones);
            maneTurn = f(mn, "turn", maneTurn);
            maneTurnMax = f(mn, "turn_max", maneTurnMax);
            maneBounce = f(mn, "bounce", maneBounce);
            maneBounceMax = f(mn, "bounce_max", maneBounceMax);
            maneStiffness = f(mn, "stiffness", maneStiffness);
            maneDamping = f(mn, "damping", maneDamping);
            maneSoft = f(mn, "soft", maneSoft);
            maneSideLimit = f(mn, "side_max", maneSideLimit);
        }
        modelScale = f(o, "scale", modelScale);
        rearAngle = f(o, "rear_angle", rearAngle);
        if (l != null) {
            pupilSide = "z".equals(str(l, "pupil_axis", "x"));
            pupilMin = f(l, "pupil_min", pupilMin);
            pupilMax = f(l, "pupil_max", pupilMax);
            neckShare = f(l, "neck_share", neckShare);
        }
        JsonObject ly = obj(o, "lying");
        if (ly != null) {
            lieDownTime = f(ly, "lie_down", lieDownTime);
            getUpTime = f(ly, "get_up", getUpTime);
            fallAsleepTime = f(ly, "fall_asleep", fallAsleepTime);
            wakeTime = f(ly, "wake", wakeTime);
        }
        JsonObject br = obj(o, "breath");
        if (br != null) {
            breathRest = f(br, "rate_rest", breathRest);
            breathRun = f(br, "rate_run", breathRun);
            breathAmount = f(br, "amount", breathAmount);
        }
        JsonObject fl = obj(o, "flinch");
        if (fl != null) {
            flinchStiffness = f(fl, "stiffness", flinchStiffness);
            flinchDamping = f(fl, "damping", flinchDamping);
            flinchDrop = f(fl, "drop", flinchDrop);
            flinchHead = f(fl, "head", flinchHead);
        }
        JsonObject lod = obj(o, "lod");
        if (lod != null) {
            lodFull = f(lod, "full", lodFull);
            lodMedium = f(lod, "medium", lodMedium);
        }
        if (o.has("gaits")) {
            List<Gait> list = new ArrayList<>();
            for (JsonElement g : o.getAsJsonArray("gaits")) {
                JsonObject go = g.getAsJsonObject();
                list.add(new Gait(go.get("clip").getAsString(), f(go, "from", 0), f(go, "to", 99),
                        f(go, "stride", 1), f(go, "length", 1)));
            }
            gaits = list;
        }
        gaitHysteresis = f(o, "gait_hysteresis", gaitHysteresis);
        JsonObject cl = obj(o, "clumsy");
        if (cl != null) {
            clumsy = f(cl, "amount", clumsy);
            clumsyGrown = f(cl, "grown", clumsyGrown);
            clumsySplay = f(cl, "splay", clumsySplay);
            clumsyRhythm = f(cl, "rhythm", clumsyRhythm);
            clumsyStride = f(cl, "stride_noise", clumsyStride);
            clumsyLift = f(cl, "lift_noise", clumsyLift);
            clumsyWobble = f(cl, "wobble", clumsyWobble);
            clumsyWobbleIdle = f(cl, "wobble_idle", clumsyWobbleIdle);
            stumbleMin = f(cl, "stumble_min", stumbleMin);
            stumbleMax = f(cl, "stumble_max", stumbleMax);
            stumbleDrop = f(cl, "stumble_drop", stumbleDrop);
            stumblePitch = f(cl, "stumble_pitch", stumblePitch);
            stumbleKnee = f(cl, "stumble_knee", stumbleKnee);
            clumsyHop = f(cl, "hop", clumsyHop);
            caperMin = f(cl, "caper_min", caperMin);
            caperMax = f(cl, "caper_max", caperMax);
            caperJump = f(cl, "caper_jump", caperJump);
            caperPitch = f(cl, "caper_pitch", caperPitch);
            caperKick = f(cl, "caper_kick", caperKick);
            clumsyOvershoot = f(cl, "turn_overshoot", clumsyOvershoot);
            clumsyQuickSteps = f(cl, "quick_steps", clumsyQuickSteps);
            clumsyLookLoose = f(cl, "look_loose", clumsyLookLoose);
            clumsyHoldShort = f(cl, "hold_short", clumsyHoldShort);
            clumsyLieRate = f(cl, "lie_rate", clumsyLieRate);
            clumsyGetUpFail = f(cl, "get_up_fail", clumsyGetUpFail);
            clumsyShakyTime = f(cl, "shaky_time", clumsyShakyTime);
            clumsyShaky = f(cl, "shaky", clumsyShaky);
            climbCrouch = f(cl, "climb_crouch", climbCrouch);
            climbHead = f(cl, "climb_head", climbHead);
            climbKick = f(cl, "climb_kick", climbKick);
            clumsyBalance = f(cl, "balance", clumsyBalance);
            clumsyThud = f(cl, "thud", clumsyThud);
        }
        JsonObject c = obj(o, "clips");
        if (c != null) {
            for (var en : c.entrySet()) clips.put(en.getKey(), en.getValue().getAsString());
        }
    }

    private static JsonObject obj(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonObject() ? o.getAsJsonObject(key) : null;
    }

    private static float f(JsonObject o, String key, float def) {
        return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsFloat() : def;
    }

    private static String str(JsonObject o, String key, String def) {
        if (!o.has(key)) return def;
        JsonElement e = o.get(key);
        return e.isJsonNull() ? null : e.getAsString();
    }

    private static String[] strs(JsonObject o, String key, String[] def) {
        if (!o.has(key) || !o.get(key).isJsonArray()) return def;
        JsonArray a = o.getAsJsonArray(key);
        String[] out = new String[a.size()];
        for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsString();
        return out;
    }

    private static String[] lowerOf(String[] legs) {
        String[] out = new String[legs.length];
        for (int i = 0; i < legs.length; i++) out[i] = legs[i] + "_lower";
        return out;
    }
}
