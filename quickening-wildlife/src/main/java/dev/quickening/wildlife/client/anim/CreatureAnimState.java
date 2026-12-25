package dev.quickening.wildlife.client.anim;

import dev.quickening.wildlife.anim.AnimAction;
import dev.quickening.wildlife.anim.AnimSync;
import dev.quickening.wildlife.body.LongBody;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Estado de animacion de un animal en el cliente: elige el clip de cada capa y calcula los
 * modificadores procedurales (mirar, parpadeo, terreno, inclinacion, orejas, respiracion, golpe).
 * Se actualiza una vez por fotograma y el renderizador aplica el resultado sobre la pose de los clips.
 *
 * <p>Convenio de salida (el interno de GeckoLib, igual que Blockbench): +X es la derecha del
 * animal, +Y arriba, -Z delante. Rotacion X positiva levanta el hocico o lleva el pie hacia delante;
 * Y positiva gira a la izquierda; Z positiva levanta el lado derecho.
 */
public final class CreatureAnimState {
    /** Niveles de detalle segun la distancia a la camara. */
    public static final int LOD_FULL = 0, LOD_MEDIUM = 1, LOD_CLIPS = 2;

    /** RETRY: la cria ha fallado al levantarse y se ha dejado caer otra vez. */
    private enum Lying { STAND, DOWN, LIE, UP, RETRY }

    private final RandomSource random = RandomSource.create();

    // --- Salidas para el renderizador ----------------------------------------------------------
    public int lod = LOD_FULL;
    /** El perfil con el que se ha calculado el ultimo fotograma (el de su edad, si cambia con ella). */
    AnimProfile profile;
    /** Edad con la que se dibuja (0 a {@link AnimSync#GROWN}; -1 sin saber todavia). Ver {@link #grow}. */
    int growth = -1;
    /** Lo que guarda la especie de este animal (la vaca: su aspecto y su cola). */
    Object species;
    /** Tiempo y giro del cuerpo (grados) que aun no ha recogido la especie. */
    float pendingTime, pendingTurn;
    /** Parte del giro de mirar que hace el cuello. */
    float neckShare;
    /**
     * Pixeles que se corre el modelo hacia atras para que las patas de delante queden sobre la posicion del
     * animal (0: la posicion es el centro). Esas especies llevan el cuerpo a remolque (ver LongBody) y su
     * giro ya viene suave y con los pasos medidos.
     */
    float shift;
    /** Para no meter la cabeza en una pared: giro de mas del cuello (radianes, + a la izquierda) y lo que se encoge (pixeles). */
    float wallYaw, wallPull;
    private final Spring wallTurn = new Spring(), wallShrink = new Spring();
    private float wallGoal, shrinkGoal;
    private int lastWallTick = -1;
    /** Papel del clip de la capa base (idle, walk, graze, lie_down...) y su velocidad de reproduccion. */
    public String baseRole = "idle";
    /**
     * Lo que fija la especie antes de cada fotograma (ver CreatureGeoRenderer#beforeUpdate): tumbarse
     * (o sentarse: el camello) aunque el cerebro no lo pida, y un clip de base que manda sobre todo
     * menos tumbarse (comer del caballo, encabritarse...), con su velocidad.
     */
    public boolean forceLie;
    public String forceRole;
    public float forceRate = 1f;
    /** Encabritarse (0-1): todo el modelo gira sobre las patas de atras (ver AnimProfile#rearAngle). */
    public float rear;
    /** Un latigazo de cola ya (lo pide la especie: el caballo de Minecraft mueve la cola a ratos). */
    public boolean swatNow;
    /** Crin: giro de lado de cada tramo (radianes, relativo al anterior). */
    public float[] maneSide = new float[0];
    private Spring[] maneS = new Spring[0];
    public float baseRate = 1f;
    public boolean chewing;
    /** Animaciones disparadas para este fotograma (o null). */
    public String triggerBase;
    /** Mirar: giro (Y) y cabeceo (X) de la cabeza, en radianes. */
    public float headYaw, headPitch;
    /** Pupilas (pixeles; X + hacia la derecha del animal desde el centro del ojo, Y + arriba desde la fila de abajo). */
    public float pupilX, pupilY;
    /** Apertura del parpado: 0 en reposo (tapa la fila de arriba), 1 abierto del todo, negativo caido. */
    public float lidOpen;
    /** Orejas: giro hacia la amenaza (Y) y apertura de cada una (Z), en radianes. */
    public float earYaw, earRight, earLeft;
    /** Parpado: 0 abierto, 1 cerrado. */
    public float blink;
    /** Cuerpo entero: cabeceo y alabeo (grados) y bajada (pixeles). */
    public float modelPitch, modelRoll, modelDrop;
    /** Ajuste vertical de cada pata (pixeles), en el orden de {@link AnimProfile#legs}. */
    public final float[] legOffset = new float[4];
    /**
     * Para las especies que dan las medidas de sus patas ({@link CreatureGeoRenderer#hooves}): cada casco se
     * apoya en el suelo que tiene debajo, este como este inclinado el cuerpo. {@link #hoofGround} es la
     * altura de ese suelo respecto al dibujo (pixeles) y {@link #hoofAt}, donde quedo el casco (x, z) en el
     * ultimo fotograma.
     */
    boolean planted;
    final float[] hoofGround = new float[4], hoofAt = new float[8];
    /** Lo que cada pata levanta de mas al andar (crias) y lo que sube el animal entero en un salto, en pixeles. */
    final float[] extraLift = new float[4];
    float jump;
    /** 1: los cascos siguen el suelo; 0 (tumbado, en el aire): van con el cuerpo, pero sin hundirse. */
    float standOn = 1f;
    private final double[] hoofY = {Double.NaN, Double.NaN, Double.NaN, Double.NaN};
    private final double[] hoofGoal = new double[4];
    private int lastHoofTick = -1;
    /** Lo que cada rodilla sube el pie por el terreno, con algo de inercia, y cuanto se acerca en este fotograma. */
    final float[] kneeRaise = new float[4];
    float kneeFollow = 1f;
    /** Donde estaba cada casco en el tic anterior (x, z del mundo): de ahi sale hacia donde va. */
    private final double[] hoofWas = new double[8];
    /** Respiracion: escala extra del cuerpo. */
    public float breath;
    /** Golpe: 0 nada, 1 encogida del todo. */
    public float flinch;
    /** Mandibula abierta por el sonido de ambiente (radianes, 0.31.0); {@link #vocal()} la dispara. */
    public float jawVocal;
    /** Gestos de la llama (radianes): orejas atras, nariz arriba (se suma a la cabeza). */
    public float earPin, noseUp;
    private float pinAmount, noseAmount, lipAmount;
    private float vocalStart = -100f;
    private int vocalKind = Vocal.AMBIENT;
    /**
     * Cola, por tramo (de la raiz a la punta), en radianes y relativo al tramo anterior: lift la
     * levanta hacia atras y side la lleva hacia la derecha del animal (el renderizador pone los
     * signos y los limites del perfil). shiver: temblor de la piel del lomo (radianes en Z).
     */
    public float[] tailLift = new float[0], tailSide = new float[0];
    public float shiver;
    /**
     * Giro del cuerpo tal como se dibuja (grados, del mundo). Sigue al de Minecraft, que gira de
     * golpe, a la velocidad de giro de la especie; parada, solo avanza a pasos. La cabeza mira
     * respecto a este giro, asi que va por delante.
     */
    public float renderBody = Float.NaN;
    /** Pasos de giro, por pata: desplazamiento del pie hacia la derecha y altura (pixeles). */
    public final float[] footShift = new float[4], footLift = new float[4];
    /** Escala de la zancada de cada pata al girar en marcha (la de fuera, mas larga). */
    public final float[] strideScale = {1f, 1f, 1f, 1f};
    /** Torpeza (crias): ruido en la zancada de cada pata, y giro extra de cada pata hacia delante (X) y hacia fuera (Z), en radianes. */
    public final float[] strideJitter = {1f, 1f, 1f, 1f}, legSwing = new float[4], legSplay = new float[4];
    /** Altura del paso de los clips (1 = la del clip): menos al recular o de lado. */
    public float liftScale = 1f;
    /**
     * Hacia donde van las patas: el vaiven de cada pata en X del clip se multiplica por swingX
     * (1 hacia delante; negativo al recular, asi el ciclo va al reves: el pie en el aire va hacia
     * atras y el apoyado hacia delante) y se pasa a Z por swingZ (de lado, el pie en el aire va
     * hacia donde se mueve).
     */
    public float swingX = 1f, swingZ = 0f;

    // --- Estado interno -------------------------------------------------------------------------
    private float lastTime = Float.NaN, lastDt;
    private boolean failed;
    private float speed, accel, yawRate, exertion;
    private float prevSpeed;
    /**
     * Hacia donde va respecto al cuerpo dibujado: coseno del angulo entre la velocidad sobre el suelo
     * y el frente (1 hacia delante, 0 de lado, -1 hacia atras) y {@code sideways} el seno (+ hacia
     * su derecha), suavizados. {@code retro} es lo que tiene de marcha atras (0..1), y
     * {@code strideMul} lo que mide la zancada respecto a la de ir hacia delante.
     */
    private float heading = 1f, sideways, retro, strideMul = 1f, retroLean;
    private final Spring lookYaw = new Spring(), lookPitch = new Spring();
    private final Spring pupilXs = new Spring(), pupilYs = new Spring(), lidSpring = new Spring();
    private final Spring earR = new Spring(), earL = new Spring(), earTurn = new Spring();
    private final Spring terrainPitch = new Spring(), terrainRoll = new Spring(), terrainDrop = new Spring();
    private final Spring[] legs = {new Spring(), new Spring(), new Spring(), new Spring()};
    /** Escalon: cuanto queda el dibujo por debajo de la entidad (pixeles, negativo) mientras sube. */
    private final Spring climb = new Spring();
    private double lastRenderY = Double.NaN;
    private final Spring leanRoll = new Spring(), leanPitch = new Spring();
    private final Spring flinchSpring = new Spring();
    private final float[] groundTarget = new float[4];
    private int lastGroundTick = Integer.MAX_VALUE;
    private float blinkTimer = 2f, blinkPhase = -1f;
    private float flickTimer = 4f;
    private float breathPhase;
    private int lastHurtTime;
    private Lying lying = Lying.STAND;
    private float lyingTimer;
    private int lastAlert;
    private boolean wasInWater;
    private int gait = -1;
    private float lastHeadYaw;
    // Giro
    private float bodyDelta, bodyRate;
    private boolean pivoting, pivotToGaze;
    private float pivotGoal, reachTimer;
    private float stepClock;
    private int stepHalf = -1;
    private final float[] swingFrom = new float[4];
    // Fijaciones de la mirada (grados del mundo)
    private float filtYaw = Float.NaN, filtPitch, fixYaw, fixPitch, holdTimer;
    // Torpeza de las crias (0 = adulta)
    float clumsy, stepT = 0.36f;
    private final float seed = RandomSource.create().nextFloat() * 100f;
    private float gaitPhase, walkWeight, standWeight = 1f;
    private float stumbleTimer = 3f, caperTimer = 2f, shakyTimer, caperSide = 1f;
    private int stumbleLeg;
    private final Spring stumble = new Spring(), caper = new Spring(), thud = new Spring();
    private boolean getUpFails;
    /** Dormido o durmiendose, y lo que le queda de dormirse o despertar (especies con esos clips). */
    private boolean napping;
    private float napTimer;
    /** Asustado (alerta 3: huye o le han pegado): se levanta de un salto (0.41.0). */
    private boolean hurry;
    private float upRate = 1f;
    // Cola: angulo absoluto de cada tramo (muelles en cadena) y espantar moscas
    private Spring[] tailLiftS = new Spring[0], tailSideS = new Spring[0];
    /** Cola libre (0.40.0): angulo y velocidad de cada tramo, respecto al cuerpo (radianes). */
    private float[] pendA = new float[0], pendAv = new float[0], pendS = new float[0], pendSv = new float[0];
    private float swatTimer = 3f, swatT = -1f, swatSide = 1f, swayPhase, shiverT;
    private float pivotOvershoot, overSign;

    /**
     * @param feet posiciones de las 4 patas en el modelo (x, z en pixeles, convenio interno), en el
     *             orden de {@link AnimProfile#legs}
     */
    public void update(LivingEntity entity, AnimSync sync, float bodyRot, float vanillaYaw, float vanillaPitch,
                       double distanceSq, float partialTick, AnimProfile p, float[] feet) {
        float time = (entity.tickCount + partialTick) / 20f;
        float dt = Float.isNaN(lastTime) ? 0f : Mth.clamp(time - lastTime, 0f, 0.25f);
        lastTime = time;
        lastDt = dt;
        profile = p;
        pendingTime += dt;
        triggerBase = null;
        // Boca del sonido: abre deprisa, se queda y cierra (0.8 s)
        float vt = time - vocalStart;
        float open;
        if (vocalKind == Vocal.SPIT) {
            // Escupir: abre de golpe, sostiene un momento y cierra (0.6 s)
            open = vt < 0f || vt > 0.6f ? 0f : vt < 0.06f ? vt / 0.06f : vt < 0.3f ? 1f : 1f - (vt - 0.3f) / 0.3f;
        } else {
            open = vt < 0f || vt > 0.8f ? 0f : vt < 0.1f ? vt / 0.1f : vt < 0.45f ? 1f : 1f - (vt - 0.45f) / 0.35f;
        }
        jawVocal = open * (vocalKind == Vocal.SPIT ? p.jawSpit : p.jawVocal) * Mth.DEG_TO_RAD;
        if (p.gestureEarPin != 0f || p.gestureNoseUp != 0f || p.gestureLip != 0f) {
            // Avisando: orejas pegadas y nariz arriba; con mal sabor de boca, labio colgando y orejas medio atras.
            float pinGoal = sync.has(AnimSync.ANGRY) ? 1f : sync.has(AnimSync.SOUR) ? 0.45f : 0f;
            pinAmount = approach(pinAmount, pinGoal, dt * 4f);
            noseAmount = approach(noseAmount, sync.has(AnimSync.WARN) ? 1f : 0f, dt * 3.5f);
            lipAmount = approach(lipAmount, sync.has(AnimSync.SOUR) && !sync.has(AnimSync.WARN) ? 1f : 0f, dt * 1.5f);
            earPin = pinAmount * p.gestureEarPin * Mth.DEG_TO_RAD;
            noseUp = noseAmount * p.gestureNoseUp * Mth.DEG_TO_RAD;
            jawVocal = Math.max(jawVocal, lipAmount * p.gestureLip * Mth.DEG_TO_RAD);
        }

        double dist = Math.sqrt(distanceSq);
        lod = failed ? LOD_CLIPS : dist <= p.lodFull ? LOD_FULL : dist <= p.lodMedium ? LOD_MEDIUM : LOD_CLIPS;

        // Movimiento real sobre el suelo (bloques por segundo), suavizado.
        double dx = entity.getX() - entity.xo, dz = entity.getZ() - entity.zo;
        float raw = (float) Math.sqrt(dx * dx + dz * dz) * 20f;
        float k = 1f - (float) Math.exp(-dt * 10f);
        speed += (raw - speed) * k;
        if (dt > 0f) {
            accel += ((speed - prevSpeed) / dt - accel) * (1f - (float) Math.exp(-dt * 4f));
        }
        prevSpeed = speed;
        if (raw > 0.05f) {
            float yaw = (Float.isNaN(renderBody) ? bodyRot : renderBody) * Mth.DEG_TO_RAD;
            double len = Math.sqrt(dx * dx + dz * dz);
            float c = (float) ((-dx * Mth.sin(yaw) + dz * Mth.cos(yaw)) / len);
            // Derecha del animal: (-cos, -sin)
            float sd = (float) ((-dx * Mth.cos(yaw) - dz * Mth.sin(yaw)) / len);
            float kh = 1f - (float) Math.exp(-dt * 8f);
            heading += (c - heading) * kh;
            sideways += (sd - sideways) * kh;
            float n = (float) Math.sqrt(heading * heading + sideways * sideways);
            if (n > 1e-3f) { heading /= n; sideways /= n; }
        }
        exertion += (Math.min(1f, speed / 5f) - exertion) * (1f - (float) Math.exp(-dt / 4f));

        AnimAction action = sync.actionKind();
        boolean sleeping = sync.has(AnimSync.SLEEPING);
        // Torpeza: mucha al nacer, casi nada al crecer.
        clumsy = p.clumsy > 0f ? Mth.lerp(sync.youth(), p.clumsyGrown, p.clumsy) : 0f;
        stepT = p.stepTime * (1f - p.clumsyQuickSteps * clumsy);
        hurry = sync.alert() >= 3;
        updateLying(sync.has(AnimSync.LYING) || forceLie, dt, p);
        chooseBase(action, sync, p);
        retroLean += (retro - retroLean) * (1f - (float) Math.exp(-dt * 5f));
        oneShots(entity, sync);
        turnBody(bodyRot, p, dt);
        pendingTurn += bodyDelta;
        if (p.fallAsleepTime > 0f) sleeping = napping;
        neckShare = sync.has(AnimSync.EATING) ? 1f : p.neckShare;
        if (dt > 0f) yawRate += (bodyDelta / dt - yawRate) * k;
        bodyRate = yawRate;

        // Capa media: mirar y parpadear (hasta 48 bloques)
        if (lod <= LOD_MEDIUM) {
            look(entity, sync, bodyRot, renderBody, vanillaYaw, vanillaPitch, partialTick, p, dt, action, sleeping);
            blink(sync, p, dt, sleeping);
            ears(sync, p, dt, sleeping);
        } else {
            headYaw = headPitch = pupilX = pupilY = lidOpen = earYaw = earRight = earLeft = blink = 0f;
            filtYaw = Float.NaN;
        }
        // Capa completa: terreno, inercia, respiracion y golpe (hasta 24 bloques)
        if (lod == LOD_FULL) {
            if (shift == 0f) climbStep(entity, partialTick, p, dt);
            terrain(entity, partialTick, renderBody, p, dt, feet);
            if (planted) hooves(entity, partialTick, renderBody, dt);
            if (shift != 0f) walls(entity, dt);
            steps(p, dt, feet);
            lean(p, dt);
            if (clumsy > 0f) clumsy(p, dt, time);
            if (clumsy > 0f && p.climbCrouch > 0f) struggle(entity, sync, p, dt, time);
            breathPhase = (breathPhase + dt * Mth.lerp(exertion, p.breathRest, p.breathRun)) % 1f;
            breath = p.breathAmount * (1f + exertion) * Mth.sin(breathPhase * Mth.TWO_PI);
            tail(sync, action, p, dt, sleeping);
            mane(p, dt);
            if (entity.hurtTime > lastHurtTime) flinchSpring.kick(9f);
            flinch = Mth.clamp(flinchSpring.update(0f, p.flinchStiffness, p.flinchDamping, dt), -0.3f, 1.2f);
        } else {
            dropping = brink = false;
            landing = 0f;
            wallYaw = wallPull = 0f;
            modelPitch = modelRoll = modelDrop = breath = flinch = shiver = 0f;
            for (int i = 0; i < tailLift.length; i++) { tailLift[i] = 0f; tailSide[i] = 0f; }
            for (int i = 0; i < maneSide.length; i++) { maneSide[i] = 0f; maneS[i].snap(0f); }
            for (Spring sp : tailLiftS) sp.snap(0f);
            for (Spring sp : tailSideS) sp.snap(0f);
            java.util.Arrays.fill(pendA, 0f); java.util.Arrays.fill(pendAv, 0f); java.util.Arrays.fill(pendS, 0f); java.util.Arrays.fill(pendSv, 0f);
            for (int i = 0; i < 4; i++) legOffset[i] = 0f;
            terrainPitch.snap(0f); terrainRoll.snap(0f); terrainDrop.snap(0f); leanRoll.snap(0f); leanPitch.snap(0f);
            climb.snap(0f);
            java.util.Arrays.fill(hoofY, Double.NaN);
            shoulderY = Double.NaN;
            lastRenderY = Double.NaN;
            for (Spring s : legs) s.snap(0f);
            flinchSpring.snap(0f);
            for (int i = 0; i < 4; i++) {
                footShift[i] = 0f; footLift[i] = 0f; strideScale[i] = 1f;
                strideJitter[i] = 1f; legSwing[i] = 0f; legSplay[i] = 0f;
            }
            stumble.snap(0f); caper.snap(0f); thud.snap(0f);
            stepClock = 0f;
            stepHalf = -1;
        }
        lastHurtTime = entity.hurtTime;
    }

    // --- Capa base ------------------------------------------------------------------------------

    private void updateLying(boolean wantLie, float dt, AnimProfile p) {
        lyingTimer -= dt;
        switch (lying) {
            // La cria se deja caer de golpe (el clip mas rapido) y da un golpe al llegar al suelo.
            case STAND -> { if (wantLie && speed < 0.4f && !hurry) { lying = Lying.DOWN; lyingTimer = p.lieDownTime / lieRate(p); } }
            case DOWN -> {
                if (!wantLie || hurry) standUp(p);
                else if (lyingTimer <= 0f) { lying = Lying.LIE; if (clumsy > 0f) thud.kick(-14f * clumsy * p.clumsyThud); }
            }
            case LIE -> {
                // Dormido, primero despierta (salvo que ya haya echado a andar)
                boolean drowsy = p.wakeTime > 0f && (napping || napTimer > 0f) && speed < 0.15f;
                if (!wantLie && !drowsy || speed > 0.8f || hurry) standUp(p);
            }
            case UP -> {
                // Primer intento fallido: a mitad de levantarse se vuelve a caer.
                if (getUpFails && lyingTimer <= p.getUpTime - 0.75f) {
                    getUpFails = false;
                    lying = Lying.RETRY;
                    lyingTimer = 0.6f + random.nextFloat() * 0.5f;
                    thud.kick(-10f * clumsy * p.clumsyThud);
                } else if (lyingTimer <= 0f) {
                    lying = Lying.STAND;
                    shakyTimer = p.clumsyShakyTime * clumsy;
                }
            }
            case RETRY -> {
                if (wantLie && speed < 0.4f) lying = Lying.LIE;
                else if (lyingTimer <= 0f) { lying = Lying.UP; lyingTimer = p.getUpTime / upRate; }
            }
        }
    }

    private void standUp(AnimProfile p) {
        lying = Lying.UP;
        // Con un susto, el clip de levantarse va a 2,5x (0,64 s) y sin tropiezos
        upRate = hurry ? 2.5f : 1f;
        lyingTimer = p.getUpTime / upRate;
        napping = false;
        napTimer = 0f;
        getUpFails = !hurry && clumsy > 0f && random.nextFloat() < p.clumsyGetUpFail * clumsy;
    }

    /**
     * Cambia la edad con la que se dibuja. Espera a que acabe de tumbarse, levantarse, dormirse o
     * despertar: cada edad tiene sus clips y cambiarlos a medias los empezaria de nuevo.
     */
    void grow(int value) {
        if (growth < 0 || (lying == Lying.STAND || lying == Lying.LIE) && napTimer <= 0f) growth = value;
    }

    /** Lo que tiene de dormido al dormirse o despertar: 0 despierto, 1 dormido. */
    private float drowsiness(AnimProfile p) {
        if (napTimer <= 0f) return napping ? 1f : 0f;
        return napping ? 1f - napTimer / p.fallAsleepTime : napTimer / p.wakeTime;
    }

    private float lieRate(AnimProfile p) {
        return 1f + p.clumsyLieRate * clumsy;
    }

    /** El animal hace su sonido de ambiente: abre la boca. */
    /** Si esta tumbado, tumbandose o levantandose (no de pie). */
    public boolean lyingNow() { return lying != Lying.STAND; }

    public void vocal(int kind) {
        vocalKind = kind;
        vocalStart = Float.isNaN(lastTime) ? 0f : lastTime;
    }

    private void chooseBase(AnimAction action, AnimSync sync, AnimProfile p) {
        baseRate = 1f;
        chewing = false;
        strideMul = liftScale = swingX = 1f;
        swingZ = retro = 0f;
        switch (lying) {
            case DOWN -> { baseRole = "lie_down"; baseRate = lieRate(p); return; }
            case UP -> { baseRole = "get_up"; baseRate = upRate; return; }
            case RETRY -> { baseRole = "lie"; return; }
            case LIE -> {
                boolean asleep = sync.has(AnimSync.SLEEPING);
                if (p.fallAsleepTime > 0f) {
                    // Entre tumbado y dormido hay un clip que baja la cabeza despacio, y otro para volver
                    napTimer -= lastDt;
                    if (napTimer <= 0f && asleep != napping) {
                        napping = asleep;
                        napTimer = asleep ? p.fallAsleepTime : p.wakeTime;
                    }
                    baseRole = napTimer > 0f ? napping ? "fall_asleep" : "wake" : napping ? "sleep" : "lie";
                    chewing = !napping && napTimer <= 0f;
                    return;
                }
                baseRole = asleep ? "sleep" : "lie";
                chewing = !asleep;
                return;
            }
            default -> {}
        }
        if (forceRole != null) {
            baseRole = forceRole;
            baseRate = forceRate;
            return;
        }
        // Bajar un bloque de un salto: se asoma, salta y cae
        if (dropping) {
            baseRole = "hop_down";
            return;
        }
        if (landing > 0f) {
            landing -= lastDt;
            // Si echa a andar o a correr, no espera a acabar de ponerse firme
            if (landing > 0f && (speed < 1f || landing > LAND - 0.25f)) {
                baseRole = "hop_land";
                return;
            }
            landing = 0f;
        }
        if (peeking(sync)) {
            baseRole = "hop_ready";
            return;
        }
        // Locomocion: el clip y su velocidad siguen a la velocidad real (sin patinar).
        int g = pickGait(p);
        if (g >= 0) {
            AnimProfile.Gait gt = p.gaits.get(g);
            baseRole = gt.clip();
            // Recular o ir de lado: pasos mucho mas cortos y bajos, y mas seguidos para no patinar.
            swingX = heading >= 0f ? heading : heading * p.backwardStride;
            swingZ = sideways * p.lateralStride * SIDE_SIGN;
            strideMul = Math.max(0.2f, (float) Math.sqrt(swingX * swingX + swingZ * swingZ));
            liftScale = reverseScale(p.backwardLift, p.lateralLift);
            retro = Mth.clamp(-heading, 0f, 1f);
            // Un ciclo del clip (length segundos) avanza stride bloques: velocidad = v * length / stride
            baseRate = Mth.clamp(speed / (gt.stride() * strideMul) * gt.length(), 0.35f, 3f);
            // Cria: ritmo irregular
            if (clumsy > 0f) baseRate *= 1f + clumsy * p.clumsyRhythm * noise(lastTime * 1.7f, 0);
            gaitPhase = (gaitPhase + lastDt * baseRate / Math.max(0.05f, gt.length())) % 1f;
            return;
        }
        if (sync.has(AnimSync.EATING) && action == AnimAction.DRINK) baseRole = "drink";
        else if (sync.has(AnimSync.EATING)) baseRole = "graze";
        else if (sync.alert() >= 2) baseRole = "alert";
        else {
            baseRole = "idle";
            // Rumia a ratos cuando esta quieta.
            chewing = ((int) (lastTime / 15f) + System.identityHashCode(this)) % 3 == 0;
        }
    }

    /** Signo que lleva el vaiven del clip (pie adelante) al giro en Z que lleva el pie a la derecha. */
    private static final float SIDE_SIGN = 1f;

    /** Escala segun hacia donde va: 1 hacia delante, {@code lateral} de lado, {@code backward} hacia atras. */
    private float reverseScale(float backward, float lateral) {
        return heading >= 0f ? Mth.lerp(1f - heading, 1f, lateral) : Mth.lerp(-heading, lateral, backward);
    }

    private int pickGait(AnimProfile p) {
        float h = p.gaitHysteresis;
        if (gait >= 0 && gait < p.gaits.size()) {
            AnimProfile.Gait cur = p.gaits.get(gait);
            if (speed >= cur.from() - (gait == 0 ? 0.05f : h) && speed < cur.to() + h) return gait;
        }
        gait = -1;
        for (int i = 0; i < p.gaits.size(); i++) {
            AnimProfile.Gait gt = p.gaits.get(i);
            if (speed >= gt.from() && speed < gt.to()) { gait = i; break; }
        }
        return gait;
    }

    private void oneShots(LivingEntity entity, AnimSync sync) {
        int alert = sync.alert();
        if (alert == 3 && lastAlert < 3 && lying == Lying.STAND) triggerBase = "startle";
        lastAlert = alert;
        boolean inWater = entity.isInWater();
        if (wasInWater && !inWater && entity.onGround() && lying == Lying.STAND) triggerBase = "shake";
        if (inWater || entity.onGround()) wasInWater = inWater;
    }

    // --- Mirar -----------------------------------------------------------------------------------

    /**
     * Mirar por fijaciones, como los animales de verdad: la mirada se queda quieta en un punto entre
     * 1 y 4 s y luego salta, decidida, al siguiente; lo que se mueve menos de la zona muerta no la
     * mueve. El objetivo pasa antes por un filtro paso bajo, asi que el temblor de la cabeza de
     * Minecraft o de una entidad que se mueve no llega a la cabeza.
     */
    private void look(LivingEntity entity, AnimSync sync, float bodyRot, float body, float vanillaYaw, float vanillaPitch,
                      float partialTick, AnimProfile p, float dt, AnimAction action, boolean sleeping) {
        float wantYaw = bodyRot + vanillaYaw, wantPitch = vanillaPitch;
        Vec3 target = null;
        if (sync.lookEntity() >= 0) {
            Entity e = entity.level().getEntity(sync.lookEntity());
            if (e != null) target = e.getEyePosition(partialTick);
        } else if (sync.lookPos() != AnimSync.NO_POS) {
            target = Vec3.atCenterOf(BlockPos.of(sync.lookPos()));
        }
        if (target != null) {
            Vec3 eye = entity.getEyePosition(partialTick);
            double tx = target.x - eye.x, ty = target.y - eye.y, tz = target.z - eye.z;
            wantYaw = (float) (Mth.atan2(tz, tx) * Mth.RAD_TO_DEG) - 90f;
            wantPitch = (float) (-(Mth.atan2(ty, Math.sqrt(tx * tx + tz * tz)) * Mth.RAD_TO_DEG));
        }
        if (Float.isNaN(filtYaw)) {
            filtYaw = fixYaw = wantYaw;
            filtPitch = fixPitch = wantPitch;
            holdTimer = p.lookHoldMin;
        }
        float a = dt > 0f ? 1f - (float) Math.exp(-dt / Math.max(0.01f, p.lookFilter)) : 0f;
        filtYaw = Mth.wrapDegrees(filtYaw + Mth.wrapDegrees(wantYaw - filtYaw) * a);
        filtPitch += (wantPitch - filtPitch) * a;
        holdTimer -= dt;
        float off = Math.max(Math.abs(Mth.wrapDegrees(filtYaw - fixYaw)), Math.abs(filtPitch - fixPitch));
        float rawOff = Math.max(Math.abs(Mth.wrapDegrees(wantYaw - fixYaw)), Math.abs(wantPitch - fixPitch));
        if (rawOff > p.lookShift) {
            // Cambio grande (girar, algo nuevo): la cabeza va decidida y por delante, sin esperar al filtro.
            filtYaw = fixYaw = wantYaw;
            filtPitch = fixPitch = wantPitch;
            holdTimer = holdTime(sync, target, p);
        } else if (holdTimer <= 0f && off > p.lookDeadZone) {
            fixYaw = filtYaw;
            fixPitch = filtPitch;
            holdTimer = holdTime(sync, target, p);
        }

        float yaw = Mth.wrapDegrees(fixYaw - body), pitch = fixPitch;
        float yawClamped = Mth.clamp(yaw, -p.lookMaxYaw, p.lookMaxYaw);
        float pitchClamped = Mth.clamp(pitch, -p.lookMaxPitchUp, p.lookMaxPitchDown);
        float yawWeight = 1f, pitchWeight = 1f;
        boolean settling = napping || napTimer > 0f;
        if (sleeping || settling || lying == Lying.DOWN || lying == Lying.UP || lying == Lying.RETRY) yawWeight = pitchWeight = 0f;
        else if (lying == Lying.LIE) pitchWeight = 0.3f;
        else if (sync.has(AnimSync.EATING)) { yawWeight = 0.25f; pitchWeight = 0f; }
        // La cria tiene el muelle mas suelto: la cabeza se pasa un poco y vuelve.
        float damping = p.lookDamping * (1f - p.clumsyLookLoose * clumsy);
        // Al dormirse deja de mirar poco a poco.
        float stiffness = settling ? p.lookStiffness * 0.09f : p.lookStiffness;
        if (settling) damping *= 0.3f;
        float sy = lookYaw.update(yawClamped * yawWeight, stiffness, damping, dt);
        float sp = lookPitch.update(pitchClamped * pitchWeight, stiffness, damping, dt);
        headYaw = -sy * Mth.DEG_TO_RAD;
        headPitch = -sp * Mth.DEG_TO_RAD;
        // Reculando, la cabeza algo baja, mirando lo que tiene delante.
        headPitch -= retroLean * p.backwardHead * Mth.DEG_TO_RAD;

        // Los ojos miran de verdad: apuntan a lo que quiere mirar (sin esperar a la fijacion de la
        // cabeza) respecto a hacia donde apunta la cabeza ahora. Asi se adelantan a la cabeza, cubren
        // lo que la cabeza no alcanza y siguen solos lo que se mueve dentro de la zona muerta.
        float eyeYaw = Mth.wrapDegrees(filtYaw - body) - sy;
        float eyePitch = filtPitch - sp;
        float sat = Math.max(1f, p.pupilSaturate);
        float px = sleeping ? 0f : Mth.clamp(eyeYaw / sat, -1f, 1f) * p.pupilRangeX;
        float up = sleeping ? 0f : -Mth.clamp(eyePitch / sat, -1f, 1f);
        // Rapidas (sacadas) y sin rebote.
        pupilX = pupilXs.update(px, 600f, 50f, dt);
        pupilY = Math.max(0f, pupilYs.update(Math.max(0f, up) * p.pupilRangeY, 600f, 50f, dt));
        // El parpado se abre lo que haga falta para no tapar la pupila, y mas en alerta; mirando
        // abajo cae un poco.
        float open = pupilY;
        int alertLevel = sync.alert();
        if (alertLevel >= 3) open = Math.max(open, p.lidAlert3);
        else if (alertLevel >= 2) open = Math.max(open, p.lidAlert2);
        if (open <= 0f && up < 0f) open = up * p.lidDroop;
        if (sleeping) open = 0f;
        lidOpen = Mth.clamp(lidSpring.update(open, 300f, 35f, dt), -p.lidDroop, 1f);
        // Nunca por debajo de la pupila (el muelle va un poco por detras)
        lidOpen = Math.max(lidOpen, Math.min(1f, pupilY));

        // Orejas hacia la amenaza
        float turn = 0f;
        if (target != null && sync.alert() > 0) turn = Mth.clamp((yaw - sy) * 0.6f, -p.earTurn, p.earTurn);
        earYaw = -earTurn.update(turn, 60f, 12f, dt) * Mth.DEG_TO_RAD;

        // La velocidad de giro de la cabeza empuja las orejas (inercia)
        float headVel = dt > 0f ? (sy - lastHeadYaw) / dt : 0f;
        lastHeadYaw = sy;
        if (lod == LOD_FULL) {
            earR.kick(-headVel * p.earInertia * Mth.DEG_TO_RAD * 2f);
            earL.kick(-headVel * p.earInertia * Mth.DEG_TO_RAD * 2f);
        }
    }

    private float holdTime(AnimSync sync, Vec3 target, AnimProfile p) {
        float hold = Mth.lerp(random.nextFloat(), p.lookHoldMin, p.lookHoldMax);
        if (sync.alert() >= 2 || (target != null && sync.alert() > 0)) hold *= p.lookAlertHold;
        // En marcha mira por donde va: fijaciones cortas.
        if (gait >= 0) hold *= 0.3f;
        // La cria es curiosa: cambia antes de sitio.
        return hold * (1f - p.clumsyHoldShort * clumsy);
    }

    // --- Giro del cuerpo ------------------------------------------------------------------------

    /**
     * El cuerpo dibujado sigue al de Minecraft sin girar de golpe: en marcha, con suavidad y como
     * mucho a turn_rate grados por segundo; parado (pivot_when_stopped), a pasos: el giro avanza a
     * empujones mientras un par de patas en diagonal pisa y el otro da el paso.
     */
    private void turnBody(float bodyRot, AnimProfile p, float dt) {
        if (Float.isNaN(renderBody) || lod == LOD_CLIPS) {
            renderBody = bodyRot;
            bodyDelta = 0f;
            pivoting = false;
            return;
        }
        float diff = Mth.wrapDegrees(bodyRot - renderBody);
        if (shift != 0f) {
            pivoting = gait < 0 && lying == Lying.STAND && Math.abs(diff) > 0.01f;
            renderBody = bodyRot;
            bodyDelta = diff;
            return;
        }
        float step;
        if (lying != Lying.STAND) {
            step = 0f;
            pivoting = false;
            reachTimer = 0f;
        } else if (gait >= 0) {
            pivoting = false;
            float sprint = Mth.clamp((speed - 3.2f) / 1.4f, 0f, 1f);
            float rate = Mth.lerp(sprint, p.turnRate, p.turnRateSprint);
            step = Math.min(Math.abs(diff) * p.turnEase, rate) * dt;
        } else {
            // Parada: mirar no gira el cuerpo. Solo gira si lo que mira se sale del alcance de cabeza
            // y ojos durante un rato, o si el cuerpo de Minecraft se ha ido muy lejos.
            if (!pivoting) {
                boolean far = Math.abs(diff) > p.turnFarLag;
                boolean outOfReach = !Float.isNaN(filtYaw)
                        && Math.abs(Mth.wrapDegrees(filtYaw - renderBody)) > p.lookMaxYaw + p.eyeReach;
                reachTimer = outOfReach ? reachTimer + dt : 0f;
                if (far || reachTimer > p.turnAfter) {
                    pivoting = true;
                    pivotToGaze = !far;
                    reachTimer = 0f;
                    // La cria se pasa del angulo y luego corrige.
                    pivotOvershoot = clumsy * p.clumsyOvershoot * (0.5f + 0.5f * random.nextFloat());
                    overSign = 0f;
                }
            }
            if (pivoting) {
                if (pivotToGaze && !Float.isNaN(filtYaw)) pivotGoal = filtYaw;
                else pivotGoal = bodyRot;
                diff = Mth.wrapDegrees(pivotGoal - renderBody);
                if (pivotOvershoot > 0f) {
                    if (overSign == 0f) overSign = Math.signum(diff);
                    float over = Mth.wrapDegrees(pivotGoal + overSign * pivotOvershoot - renderBody);
                    if (Math.abs(over) < 1.5f || Math.signum(over) != overSign) pivotOvershoot = 0f;
                    else diff = over;
                }
                if (Math.abs(diff) < 1.5f && pivotOvershoot == 0f) pivoting = false;
            }
            if (pivoting) {
                // Empuje con forma de campana en cada medio ciclo de pasos (media 1).
                float u = (stepClock / stepT) % 1f;
                float pulse = lod == LOD_FULL ? 2f * Mth.square(Mth.sin(Mth.PI * u)) : 1f;
                step = Math.min(Math.abs(diff), p.turnRate * p.pivotRate * pulse * dt);
            } else step = 0f;
        }
        float delta = Math.copySign(Math.min(step, Math.abs(diff)), diff);
        // En marcha, nunca mas de max_lag por detras del cuerpo de verdad.
        float rest = diff - delta;
        if (gait >= 0 && lying == Lying.STAND && Math.abs(rest) > p.turnMaxLag) delta = diff - Math.copySign(p.turnMaxLag, rest);
        renderBody = Mth.wrapDegrees(renderBody + delta);
        bodyDelta = delta;
    }

    /**
     * Patas al girar. Parada: pares en diagonal (delante derecha + detras izquierda, y al reves) dan
     * pasos; los pies apoyados se quedan donde estan en el mundo mientras el cuerpo gira encima (no
     * patinan) y el que da el paso se recoloca un poco hacia el giro. En marcha, la zancada del lado
     * de fuera es mas larga y la de dentro mas corta.
     */
    private void steps(AnimProfile p, float dt, float[] feet) {
        float k = 1f - (float) Math.exp(-dt * 8f);
        float turning = Mth.clamp(bodyRate / Math.max(1f, p.turnRate), -1f, 1f);
        boolean walking = gait >= 0;
        for (int i = 0; i < 4; i++) {
            // derecha: 0 y 2; si gira a la derecha (yaw +), las de fuera son las izquierdas.
            float side = (i == 0 || i == 2) ? 1f : -1f;
            float want = walking ? 1f - side * p.strideBias * turning : 1f;
            strideScale[i] += (want - strideScale[i]) * k;
        }
        if (walking || lying != Lying.STAND) {
            for (int i = 0; i < 4; i++) {
                footShift[i] -= footShift[i] * k;
                footLift[i] -= footLift[i] * k;
            }
            stepClock = 0f;
            stepHalf = -1;
            return;
        }
        boolean settle = false;
        for (int i = 0; i < 4; i++) settle |= Math.abs(footShift[i]) > 0.4f;
        boolean active = pivoting || settle || footLift[0] + footLift[1] + footLift[2] + footLift[3] > 0.05f;
        if (!active) {
            stepClock = 0f;
            stepHalf = -1;
            for (int i = 0; i < 4; i++) footLift[i] -= footLift[i] * k;
            return;
        }
        stepClock += dt;
        int half = (int) (stepClock / stepT);
        float u = (stepClock / stepT) - half;
        boolean firstPair = (half & 1) == 0;
        if (half != stepHalf) {
            stepHalf = half;
            for (int i = 0; i < 4; i++) swingFrom[i] = footShift[i];
        }
        float dTheta = bodyDelta * Mth.DEG_TO_RAD;
        float dir = Math.signum(bodyRate);
        // Lo que gira el cuerpo en medio ciclo de pasos (radianes), para adelantar el pie que se mueve.
        float perStep = pivoting ? p.turnRate * p.pivotRate * stepT * Mth.DEG_TO_RAD : 0f;
        for (int i = 0; i < 4; i++) {
            float z = feet[i * 2 + 1];
            boolean swinging = firstPair ? (i == 0 || i == 3) : (i == 1 || i == 2);
            if (swinging) {
                float target = Mth.clamp(-z * dir * perStep * 0.5f, -p.stepMaxShift, p.stepMaxShift);
                float s = u * u * (3f - 2f * u);
                footShift[i] = Mth.lerp(s, swingFrom[i], target);
                float need = Mth.clamp(Math.abs(swingFrom[i] - target) / 1.5f, 0f, 1f);
                float lift = i < 2 ? p.stepLiftFront : p.stepLiftHind;
                footLift[i] = Mth.sin(Mth.PI * u) * lift * need;
            } else {
                // Apoyado: el pie se queda quieto en el mundo mientras el cuerpo gira encima.
                footShift[i] = Mth.clamp(footShift[i] + z * dTheta, -p.stepMaxShift, p.stepMaxShift);
                footLift[i] -= footLift[i] * k;
            }
        }
    }

    private void blink(AnimSync sync, AnimProfile p, float dt, boolean sleeping) {
        if (napping || napTimer > 0f) {
            // Se le van cerrando los ojos: una cabezada y, al final, del todo
            float d = drowsiness(p), shut = Mth.clamp((d - 0.65f) / 0.28f, 0f, 1f);
            blink = Math.max(shut * shut * (3f - 2f * shut), 0.6f * Mth.sin(Mth.PI * Mth.clamp((d - 0.12f) / 0.4f, 0f, 1f)));
            blink = Math.max(blink, p.restingClosed);
            blinkPhase = -1f;
            return;
        }
        if (sleeping) { blink = 1f; blinkPhase = -1f; return; }
        float b = 0f;
        if (blinkPhase >= 0f) {
            blinkPhase += dt;
            if (blinkPhase >= p.blinkDuration) blinkPhase = -1f;
            else b = Mth.sin(Mth.PI * blinkPhase / p.blinkDuration);
        } else {
            blinkTimer -= dt;
            if (blinkTimer <= 0f) {
                blinkPhase = 0f;
                float factor = sync.alert() >= 2 ? p.blinkAlertFactor : 1f;
                blinkTimer = Mth.lerp(random.nextFloat(), p.blinkMin, p.blinkMax) * factor;
            }
        }
        if (lying == Lying.LIE) b = Math.max(b, p.restingClosed);
        blink = b;
    }

    private void ears(AnimSync sync, AnimProfile p, float dt, boolean sleeping) {
        // Erguidas segun la alerta; caidas al dormir. Las orejas salen hacia los lados en reposo
        // (rotacion del modelo); esto se suma encima: Z positiva sube la punta de la derecha.
        float perk = sleeping ? -0.05f : 0.06f * sync.alert();
        if (lod == LOD_FULL) {
            earRight = earR.update(perk, p.earStiffness, p.earDamping, dt);
            earLeft = -earL.update(perk, p.earStiffness, p.earDamping, dt);
        } else {
            earRight = perk;
            earLeft = -perk;
        }
        if (!sleeping) {
            flickTimer -= dt;
            if (flickTimer <= 0f) {
                flickTimer = Mth.lerp(random.nextFloat(), p.flickMin, p.flickMax);
                // Sacudida de una oreja: un empujon al muelle (sube la punta, rebota y vuelve).
                // Antes era un clip aditivo, pero GeckoLib quita la rotacion de reposo del hueso
                // mientras suena uno, y la oreja se metia en la cabeza.
                if (random.nextBoolean()) earR.kick(p.flickKick);
                else earL.kick(p.flickKick);
            }
        }
    }

    // --- Terreno e inercia ------------------------------------------------------------------------

    /**
     * Subir un escalon andando. Con STEP_HEIGHT 1 el servidor sube a la vaca un bloque de golpe (y el
     * cliente lo reparte en uno o tres tics): si el dibujo sube mas deprisa de lo que se puede andar,
     * pisando el suelo, se queda abajo esa diferencia y la recupera con un muelle durante una zancada.
     * Mientras, el terreno ve las patas de delante ya arriba y las de atras abajo: el cuerpo va
     * inclinado hacia arriba hasta que las de atras pasan el borde.
     */
    private void climbStep(LivingEntity entity, float partialTick, AnimProfile p, float dt) {
        double ry = entity.getPosition(partialTick).y;
        if (!Double.isNaN(lastRenderY) && dt > 0f) {
            float rise = (float) (ry - lastRenderY);
            boolean grounded = entity.onGround() && !entity.isInWater() && !entity.isPassenger();
            // Mas de 1,6 bloques de golpe no es un escalon (un /tp, por ejemplo).
            if (grounded && rise > 0f && rise < 1.6f && rise / dt > p.climbMinSpeed) climb.value -= rise * 16f;
        }
        lastRenderY = ry;
        climb.update(0f, p.climbStiffness, p.climbDamping, dt);
        climb.value = Mth.clamp(climb.value, -24f, 0f);
    }

    /** La cabeza sale por delante de la caja: si ahi hay bloques, se aparta hacia el lado libre o se encoge. */
    private void walls(LivingEntity entity, float dt) {
        if (entity.tickCount != lastWallTick) {
            lastWallTick = entity.tickCount;
            double size = shift / 9.0 * entity.getScale();
            wallGoal = 0f;
            shrinkGoal = 0f;
            double room = headRoom(entity, 0f, size), best = room;
            if (room < 1) {
                // Primero hacia el lado al que ya se habia apartado
                float side = wallTurn.value < 0f ? -1f : 1f;
                for (float a = 12f; a <= 84f && best < 1; a += 12f) {
                    for (int k = 0; k < 2 && best < 1; k++, side = -side) {
                        if (Math.abs(headYaw * Mth.RAD_TO_DEG + side * a) > 85f) continue;
                        double r = headRoom(entity, side * a, size);
                        if (r > best + 0.05) {
                            best = r;
                            wallGoal = side * a;
                        }
                    }
                }
                shrinkGoal = (float) ((1 - best) * (LongBody.NECK + LongBody.HEAD) * 16);
            }
        }
        wallYaw = wallTurn.update(wallGoal, 60f, 15f, dt) * Mth.DEG_TO_RAD;
        wallPull = Mth.clamp(wallShrink.update(shrinkGoal, 90f, 19f, dt), 0f, 7f);
    }

    /** Parte (0 a 1) del cuello y la cabeza que cabe si se apartan esos grados (+ a la izquierda). El cuello hace 0.6 del giro. */
    private double headRoom(LivingEntity entity, float aside, double size) {
        float body = renderBody, head = body - headYaw * Mth.RAD_TO_DEG;
        double room = 1;
        Vec3 from = LongBody.throat(entity.getX(), entity.getY(), entity.getZ(), body, size);
        for (int side = -1; side <= 1; side += 2) {
            Vec3 way = LongBody.muzzle(body - headYaw * neckShare * Mth.RAD_TO_DEG - 0.6f * aside, head - aside, side, size);
            var hit = entity.level().clip(new net.minecraft.world.level.ClipContext(from, from.add(way),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, entity));
            if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) room = Math.min(room, hit.getLocation().distanceTo(from) / way.length());
        }
        return room;
    }

    /** Lo que se agacha una vaca con las patas de atras mas abajo (pixeles). */
    private static final float SAG = 4f;
    /** Lo que queda la cadera de una vaca por encima del hombro (pixeles). */
    private static final float HIP = 3.3f;

    /** Lo que se inclina una cria con las patas de atras colgando (grados). */
    private static final float HANG_PITCH = 28f;
    /** Lo que puede bajar la cadera de una cria hacia el suelo que tiene debajo (parte de lo que hay entre las patas). */
    private static final float RUMP_ROOM = 0.45f;

    /** Si es una cria en el aire de un saltito para bajar un bloque, y la altura desde la que salto. */
    private boolean dropping;
    private double perch = Double.NaN;
    /** A que altura se dibujo la ultima vez, para los hombros y para los cascos. */
    private double lastDrawn, lastHoofDrawn;

    /** Lo que dura el clip de caer (segundos) y lo que le queda. */
    private static final float LAND = 0.9f;
    private float landing;
    /** Si tiene delante un bloque que bajar. */
    private boolean brink;

    /** Asomada al borde, pensandose el salto. */
    private boolean peeking(AnimSync sync) {
        return brink && speed < 0.6f && sync.has(AnimSync.CLIMBING);
    }

    private static boolean brink(LivingEntity entity, float bodyRot) {
        double fx = -Mth.sin(bodyRot * Mth.DEG_TO_RAD) * 0.5, fz = Mth.cos(bodyRot * Mth.DEG_TO_RAD) * 0.5;
        return groundHeight(entity.level(), entity.getX() + fx, entity.getY(), entity.getZ() + fz, 0.6, 1.0, -1f) < -0.6f;
    }

    /**
     * Un bloque al que las manos de una cria no llegan desde donde pisa: suben cuando la lleva el salto. Si
     * no, para alcanzarlo se le saldrian por encima del lomo.
     */
    private boolean beyond(LivingEntity entity, float h) {
        return clumsy > 0f && h > 0.35f && !Double.isNaN(perch) && entity.getY() + h - perch > 0.6;
    }

    private boolean dropping(LivingEntity entity, float bodyRot) {
        if (entity.onGround() || entity.isInWater() || entity.isPassenger() || !entity.isBaby() || Double.isNaN(perch)) {
            perch = entity.getY();
            return false;
        }
        if (dropping) return true;
        // Bajo las patas o un poco por delante, el suelo queda mucho mas abajo que el de donde salio
        double fx = -Mth.sin(bodyRot * Mth.DEG_TO_RAD), fz = Mth.cos(bodyRot * Mth.DEG_TO_RAD);
        for (double at = 0; at < 0.5; at += 0.4) {
            float h = groundHeight(entity.level(), entity.getX() + fx * at, entity.getY(), entity.getZ() + fz * at, 0.6, 3.4, -4f);
            if (entity.getY() + h < perch - 0.6) return true;
        }
        return false;
    }

    /** Altura del mundo a la que van los hombros (menos lo que miden): sigue sin tirones el suelo de las patas de delante. */
    private double shoulderY = Double.NaN;

    /** Lo que quedan los hombros por encima de donde los pondria la entidad (pixeles). */
    private float shoulders(LivingEntity entity, float partialTick, double goal, float dt) {
        double drawn = entity.getPosition(partialTick).y;
        if (Double.isNaN(shoulderY) || Math.abs(goal - shoulderY) > 2) shoulderY = goal;
        // En el aire de un saltito, los hombros van con el animal y no con el suelo
        if (dropping) shoulderY = drawn + (shoulderY - lastDrawn) * Math.exp(-dt * 20f);
        else shoulderY += (goal - shoulderY) * (1 - Math.exp(-dt * 11f));
        lastDrawn = drawn;
        return (float) (shoulderY - drawn) * 16f / entity.getScale();
    }

    /** Alturas del mundo del suelo de las patas de delante y de las de atras. */
    private double frontY, hindY;
    /** Altura del mundo de lo mas alto que tiene una cria bajo la cadera. */
    private double rumpY;
    /** Altura del mundo del suelo que tiene justo debajo de la cadera. */
    private double hipY;
    /** El escalon mas alto que ha visto {@link #ramp}: por encima de medio bloque no es una cuesta, es un borde. */
    private float sheer;
    /** Cuanto cuentan para una cria las reglas del borde de un bloque (0 a 1). */
    private float edge;
    /** Lo mas que pueden quedar las patas de atras por debajo de las de delante (bloques): mas es un hueco. */
    private static final float TRAIL_DROP = 1.6f;

    /**
     * Altura media (sobre la entidad) del suelo de un bloque a lo largo del cuerpo, alrededor de un punto. Una
     * escalera sale como una rampa lisa: andando, el torso no va a tirones de escalon en escalon.
     */
    private float ramp(LivingEntity entity, double x, double z, double fx, double fz, float none) {
        float sum = 0f, was = 0f;
        for (int k = 0; k < 5; k++) {
            double at = k * 0.2 - 0.3;
            float h = groundHeight(entity.level(), x + fx * at, entity.getY(), z + fz * at, 1.6, 2.4, none);
            if (k > 0) sheer = Math.max(sheer, Math.abs(h - was));
            was = h;
            sum += h;
        }
        return sum / 5f;
    }

    /** Lo que puede quedar el suelo de las patas de atras de una cria parada por encima del de las de delante (bloques). */
    private float hindMost = 1.05f;

    private float tooHigh(LivingEntity entity, float[] feet) {
        return hindMost = entity.isBaby() ? Math.min(1.05f, (float) LongBody.STEEP * Math.abs(feet[5] - feet[1]) / 16f) : 1.05f;
    }

    private void terrain(LivingEntity entity, float partialTick, float bodyRot, AnimProfile p, float dt, float[] feet) {
        // Las alturas del suelo se recalculan como mucho cada 2 tics. Solo para los animales con el cuerpo a remolque;
        // los demas van como en terreno llano (groundTarget a 0).
        float walk = Mth.clamp(speed / 0.8f, 0f, 1f);
        if (shift != 0f && (entity.tickCount - lastGroundTick >= (walk > 0.1f ? 1 : 2) || entity.tickCount < lastGroundTick)) {
            lastGroundTick = entity.tickCount;
            float a = (180f - bodyRot) * Mth.DEG_TO_RAD;
            float cos = Mth.cos(a), sin = Mth.sin(a);
            // Andando, las patas de delante miran el suelo algo por delante y ven el escalon que
            // viene (hasta un bloque mas alto): se levantan antes de que suba el cuerpo.
            float ahead = p.climbLookAhead * Mth.clamp(speed / 1.5f, 0f, 1f);
            double fx = -Mth.sin(bodyRot * Mth.DEG_TO_RAD) * ahead, fz = Mth.cos(bodyRot * Mth.DEG_TO_RAD) * ahead;
            for (int i = 0; i < 4; i++) {
                float lx = feet[i * 2] / 16f, lz = feet[i * 2 + 1] / 16f;
                // Con el torso inclinado, las patas de atras quedan mas cerca de las de delante
                if (i >= 2) lz = lz * Mth.cos(terrainPitch.value * Mth.DEG_TO_RAD) + HIP / 16f * Mth.sin(terrainPitch.value * Mth.DEG_TO_RAD);
                double wx = entity.getX() + lx * cos + lz * sin;
                double wz = entity.getZ() - lx * sin + lz * cos;
                boolean fore = i < 2 && ahead > 0.05f;
                if (fore) { wx += fx; wz += fz; }
                // A remolque, cada par sigue en su suelo aunque el animal este saltando el escalon. Lo que
                // hay por delante solo cuenta si sube: al bajar, primero llegan las patas
                float none = i < 2 ? 0f : (groundTarget[0] + groundTarget[1]) / 2f;
                float h = entity.isInWater() ? 0f : groundHeight(entity.level(), wx, entity.getY(), wz, 1.05, i < 2 ? 1.3 : 2.4, none);
                // Asomada a un borde, una cria no baja el pecho al vacio
                if (i < 2 && entity.isBaby() && entity.onGround() && h < -0.6f) h = 0f;
                if (i >= 2 && none - h > TRAIL_DROP) h = none;
                // Parada, una cria no puede tener la grupa en lo alto de un bloque: apoya las cuatro patas abajo
                if (i >= 2 && clumsy > 0f && walk < 0.3f && h - none > tooHigh(entity, feet)) h = none;
                if (fore) h = Math.max(h, groundHeight(entity.level(), wx - fx, entity.getY(), wz - fz, 1.05, 1.3, h));
                groundTarget[i] = i < 2 && beyond(entity, h) ? 0f : h;
            }
            float front = (groundTarget[0] + groundTarget[1]) / 2f, hind = (groundTarget[2] + groundTarget[3]) / 2f;
            // Una cria cabe en un solo escalon: tambien parada sigue la rampa
            float smooth = Math.max(walk, Mth.clamp(clumsy * 4f, 0f, 1f));
            if (smooth > 0.1f && !entity.isInWater()) {
                double bx = -Mth.sin(bodyRot * Mth.DEG_TO_RAD), bz = Mth.cos(bodyRot * Mth.DEG_TO_RAD);
                double f = feet[1] / 16f, b = feet[5] / 16f * Mth.cos(terrainPitch.value * Mth.DEG_TO_RAD);
                sheer = 0f;
                float rampF = ramp(entity, entity.getX() - bx * f, entity.getZ() - bz * f, bx, bz, front);
                float rampB = ramp(entity, entity.getX() - bx * b, entity.getZ() - bz * b, bx, bz, rampF);
                if (sheer > 0.6f) smooth = walk;
                // Ante un borde, una cria no baja el pecho antes de que bajen sus patas: quedaria de rodillas
                if (sheer > 0.6f && clumsy > 0f) rampF = Math.max(rampF, front);
                front += (rampF - front) * smooth;
                hind += (rampB - hind) * smooth;
            }
            if (clumsy > 0f) {
                // Ni el pecho ni la grupa bajan del escalon que aun pisan
                // (andando por una cuesta no: iria a tirones de peldano en peldano)
                edge = sheer > 0.6f ? 1f : 1f - walk;
                hind += Math.max(0f, Math.max(groundTarget[2], groundTarget[3]) - 0.2f - hind) * edge;
                front += Math.max(0f, Math.max(groundTarget[0], groundTarget[1]) - 0.2f - front) * edge;
                // Lo mas alto que hay bajo la cadera y un poco por delante
                double hx = Mth.sin(bodyRot * Mth.DEG_TO_RAD), hz = -Mth.cos(bodyRot * Mth.DEG_TO_RAD);
                double back = feet[5] / 16f * Mth.cos(terrainPitch.value * Mth.DEG_TO_RAD);
                float under = Math.max(groundTarget[2], groundTarget[3]);
                hipY = entity.getY() + under;
                for (double at = back; at > back - 0.35; at -= 0.15) {
                    under = Math.max(under, groundHeight(entity.level(), entity.getX() + hx * at, entity.getY(), entity.getZ() + hz * at, 1.05, 2.4, under));
                }
                rumpY = entity.getY() + under;
                // Al subir un bloque, la grupa se levanta antes de que lleguen las patas de atras: si no, los
                // muslos asomarian por encima del lomo inclinado
                if (walk > 0.1f && sheer > 0.6f && front - hind > 0.15f) {
                    float soon = groundHeight(entity.level(), entity.getX() + hx * (back - 0.3), entity.getY(), entity.getZ() + hz * (back - 0.3), 1.05, 2.4, hind);
                    if (soon > hind) hind = Math.max(hind, soon - 0.1f);
                }
            }
            frontY = entity.getY() + front;
            hindY = entity.getY() + hind;
            boolean was = dropping;
            dropping = clumsy > 0f && dropping(entity, bodyRot);
            if (was && !dropping && entity.onGround()) landing = LAND;
            brink = clumsy > 0f && entity.onGround() && brink(entity, bodyRot);
        }
        if (dropping) java.util.Arrays.fill(groundTarget, 0f);
        // Alturas respecto al dibujo, que va por debajo de la entidad mientras sube un escalon.
        float lag = climb.value / 16f;
        float[] g = {groundTarget[0] - lag, groundTarget[1] - lag, groundTarget[2] - lag, groundTarget[3] - lag};
        // 0 delante derecha, 1 delante izquierda, 2 detras derecha, 3 detras izquierda
        float front = (g[0] + g[1]) / 2f, hind = (g[2] + g[3]) / 2f;
        float right = (g[0] + g[2]) / 2f, left = (g[1] + g[3]) / 2f;
        if (shift != 0f) { front = (float) (frontY - entity.getY()); hind = (float) (hindY - entity.getY()); }
        if (dropping) { front = hind = 0f; frontY = hindY = entity.getY(); }
        float wheelbase = Math.max(0.1f, Math.abs(feet[5] - feet[1]) / 16f);
        float width = Math.max(0.1f, Math.abs(feet[0] - feet[2]) / 16f);
        float pitchT = Mth.clamp((float) Math.atan2(front - hind, wheelbase) * Mth.RAD_TO_DEG, -p.terrainMaxPitch, p.terrainMaxPitch);
        if (shift != 0f) pitchT = Mth.clamp((float) Math.asin(Mth.clamp((front - hind) / wheelbase, -1f, 1f)) * Mth.RAD_TO_DEG, -p.terrainMaxPitch, p.terrainMaxPitch);
        if (shift != 0f && clumsy > 0f) {
            // Un escalon mas alto que las patas de una cria: no apoya la grupa en el, le cuelgan las de atras
            float over = Mth.clamp(((front - hind) / wheelbase - 0.9f) / 0.4f, 0f, 1f) * Math.min(1f, clumsy * 4f);
            pitchT = Mth.lerp(over, pitchT, Math.min(pitchT, HANG_PITCH));
            // Ni la arrastra por el borde: se queda a mas de media pata de lo que tiene debajo
            float room = (float) (frontY - rumpY) / wheelbase + RUMP_ROOM;
            if (room < 1f) pitchT = Mth.lerp(edge, pitchT, Math.min(pitchT, Math.max(0f, (float) Math.asin(Math.max(room, 0f)) * Mth.RAD_TO_DEG)));
        }
        // Al bajar de un saltito va suelta: el morro arriba al salir y abajo al caer
        if (dropping) pitchT = Mth.clamp((float) entity.getDeltaMovement().y * 60f, -16f, 10f);
        float rollT = Mth.clamp((float) Math.atan2(right - left, width) * Mth.RAD_TO_DEG, -p.terrainMaxRoll, p.terrainMaxRoll);
        // Andando casi no se ladea: el lado alto cambia a cada paso
        if (shift != 0f) rollT *= 1f - 0.7f * walk;
        // Un par con una pata a cada lado de un borde no ladea a una cria
        if (shift != 0f && clumsy > 0f && Math.max(Math.abs(g[0] - g[1]), Math.abs(g[2] - g[3])) > 0.6f) rollT = 0f;
        float mean = (front + hind) / 2f;
        float dropT = Mth.clamp(mean * 16f, -p.legDown, 0f);
        if (shift != 0f) {
            // El cuerpo gira sobre los hombros, que van a su altura sobre el suelo de las patas de delante. Con
            // las patas a plomo, si las de atras no llegan a su suelo, baja un poco
            float s = Mth.sin(pitchT * Mth.DEG_TO_RAD), c = Mth.cos(pitchT * Mth.DEG_TO_RAD);
            float foot = HIP * (c - 1f) - feet[5] * s, gap = (hind - front) * 16f - foot;
            dropT = gap < 0f ? Mth.clamp(gap + 2f * p.legDown, -SAG * (1f - 0.75f * Math.min(1f, clumsy * 4f)), 0f) : Math.min(0.5f * gap, p.legDown);
        }
        // La cria se ladea de mas y corrige (muelle menos amortiguado).
        float tDamp = shift != 0f ? p.terrainDamping : p.terrainDamping * (1f - p.clumsyBalance * clumsy);
        float tp = terrainPitch.update(pitchT, p.terrainStiffness, tDamp, dt);
        float tr = terrainRoll.update(rollT, p.terrainStiffness, tDamp, dt);
        modelDrop = terrainDrop.update(dropT, p.terrainStiffness, p.terrainDamping, dt) + climb.value;
        if (shift != 0f) modelDrop += shoulders(entity, partialTick, frontY, dt);
        modelPitch = tp;
        modelRoll = tr;
        // Cada pata se estira o encoge para tocar su suelo, dentro de un limite.
        boolean standing = lying == Lying.STAND;
        float sp = Mth.sin(tp * Mth.DEG_TO_RAD), cp = Mth.cos(tp * Mth.DEG_TO_RAD), srl = Mth.sin(tr * Mth.DEG_TO_RAD);
        for (int i = 0; i < 4; i++) {
            float footY = p.terrainPivotY * (1f - cp) - feet[i * 2 + 1] * sp + feet[i * 2] * srl + modelDrop;
            float want = standing ? Mth.clamp(g[i] * 16f - footY, -p.legDown, p.legUp) : 0f;
            legOffset[i] = legs[i].update(want, p.terrainStiffness * 1.5f, p.terrainDamping, dt);
        }
    }

    /** Cuantos tics por delante mira cada casco. */
    private static final double HOOF_AHEAD = 1.6;

    /**
     * El suelo que tiene debajo cada casco, donde esta de verdad y no bajo la cadera. Se guarda en alturas
     * del mundo: asi no le afecta que el animal suba o baje entre dos tics.
     */
    private void hooves(LivingEntity entity, float partialTick, float bodyRot, float dt) {
        float size = entity.getScale();
        // Donde se dibuja, no donde acaba el tic: si no, al borde de un escalon el casco se adelanta y cae
        net.minecraft.world.phys.Vec3 at = entity.getPosition(partialTick);
        if (entity.tickCount != lastHoofTick) {
            boolean follow = entity.tickCount - lastHoofTick == 1;
            lastHoofTick = entity.tickCount;
            float a = (180f - bodyRot) * Mth.DEG_TO_RAD, cos = Mth.cos(a), sin = Mth.sin(a);
            for (int i = 0; i < 4; i++) {
                float lx = hoofAt[i * 2] * size / 16f, lz = hoofAt[i * 2 + 1] * size / 16f;
                double wx = at.x + lx * cos + lz * sin, wz = at.z - lx * sin + lz * cos;
                double mx = wx - hoofWas[i * 2], mz = wz - hoofWas[i * 2 + 1], up = 1.05;
                hoofWas[i * 2] = wx;
                hoofWas[i * 2 + 1] = wz;
                float h = groundHeight(entity.level(), wx, entity.getY(), wz, up);
                // En el aire va hacia delante: mira tambien donde va a estar, para subir antes del borde y no despues
                if (follow && mx * mx + mz * mz > 0.0016 && mx * mx + mz * mz < 1) h = Math.max(h, groundHeight(entity.level(), wx + mx * HOOF_AHEAD, entity.getY(), wz + mz * HOOF_AHEAD, up));
                // Con la cadera ya fuera del bloque, el casco que se queda atras no sigue apuntando arriba
                if (i >= 2 && clumsy > 0f && entity.getY() + h - hipY > 0.6) h = (float) (hipY - entity.getY());
                if (i >= 2 && clumsy > 0f && speed < 0.24f && entity.getY() + h - frontY > hindMost) h = (float) (frontY - entity.getY());
                if (i < 2 && beyond(entity, h)) h = 0f;
                hoofGoal[i] = entity.getY() + h;
                // Con la grupa ya encima del bloque, la pata que colgaba sube al borde en vez de quedarse dentro
                if (i >= 2 && clumsy > 0f && frontY - hoofGoal[i] > 0.6 && hipY - hoofGoal[i] > 0.6 && hipY - entity.getY() < 0.1) hoofGoal[i] = hipY;
            }
        }
        double y = at.y;
        kneeFollow = 1f - (float) Math.exp(-dt * 32f);
        for (int i = 0; i < 4; i++) {
            if (dropping) {
                // Las patas van como diga el clip del salto
                hoofY[i] = Double.isNaN(hoofY[i]) ? y : y + (hoofY[i] - lastHoofDrawn) * Math.exp(-dt * 25f);
                hoofGround[i] = (float) ((hoofY[i] - y) * 16 - climb.value) / size;
                continue;
            }
            double go = hoofGoal[i] - hoofY[i];
            hoofY[i] = Double.isNaN(hoofY[i]) || Math.abs(go) > 2 ? hoofGoal[i] : hoofY[i] + go * (1 - Math.exp(-dt * (go > 0 ? 30 : 14)));
            hoofGround[i] = (float) ((hoofY[i] - y) * 16 - climb.value) / size;
        }
        lastHoofDrawn = y;
        boolean on = !dropping && lying == Lying.STAND && (entity.onGround() || shift != 0f && hoofGoal[2] > entity.getY() - 1.3) && !entity.isInWater();
        standOn += ((on ? 1f : 0f) - standOn) * (1f - (float) Math.exp(-dt * 8f));
        jump = 0f;
        java.util.Arrays.fill(extraLift, 0f);
    }

    /**
     * Altura del suelo (relativa a {@code y}) bajo un punto, entre {@code +up} y -1 bloques. Por
     * encima de medio bloque solo cuenta si se puede pisar (no hay nada encima): un muro no es un
     * escalon.
     */
    private static float groundHeight(Level level, double x, double y, double z, double up) {
        return groundHeight(level, x, y, z, up, 1.0, -1f);
    }

    /** Hasta {@code down} bloques por debajo; si no hay suelo, {@code none}. */
    private static float groundHeight(Level level, double x, double y, double z, double up, double down, float none) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int bx = Mth.floor(x), bz = Mth.floor(z);
        double top = y + up;
        for (int by = Mth.floor(top); by >= Mth.floor(y - down); by--) {
            pos.set(bx, by, bz);
            BlockState state = level.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            // En ese punto, no la del bloque entero: una escalera tiene dos alturas
            double h = by + shape.max(net.minecraft.core.Direction.Axis.Y, z - bz, x - bx);
            if (h < by) continue;
            if (h > top + 1e-4) continue;
            if (h - y > 0.5) {
                pos.set(bx, by + 1, bz);
                if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) return 0f;
            }
            if (h < y - down) return none;
            return (float) Math.min(h - y, up);
        }
        return none;
    }

    /**
     * Cola: cuelga relajada con un vaiven lento; a ratos da un latigazo hacia un lado para espantar
     * moscas (mas a menudo quieta o pastando, a veces con un temblor de la piel), se queda atras con
     * la inercia al girar, arrancar y correr, y se levanta y se tensa con la alerta y el miedo.
     * Cada tramo sigue al anterior con un muelle mas blando: el latigazo llega a la punta con retraso.
     */
    private void tail(AnimSync sync, AnimAction action, AnimProfile p, float dt, boolean sleeping) {
        int n = p.tailBones.length;
        if (n == 0) return;
        if (tailLift.length != n) {
            tailLift = new float[n];
            tailSide = new float[n];
            tailLiftS = new Spring[n];
            tailSideS = new Spring[n];
            for (int i = 0; i < n; i++) { tailLiftS[i] = new Spring(); tailSideS[i] = new Spring(); }
        }
        int alert = sync.alert();
        boolean fear = alert >= 3 || action == AnimAction.FLEE;
        boolean standing = lying == Lying.STAND;
        float moving = Mth.clamp(speed / 1.5f, 0f, 1f);
        // Animo: tensa (menos vaiven, muelles mas duros) y levantada
        float tense = fear ? 1f : alert >= 2 ? 0.6f : alert == 1 ? 0.2f : 0f;
        float lift = p.tailHang + tense * (fear ? p.tailFearLift : p.tailAlertLift);
        // Inercia: corriendo se queda atras y arriba; al arrancar, mas; al frenar, se va hacia delante
        lift += Math.min(p.tailSpeedMax, p.tailSpeedLift * speed) + Mth.clamp(p.tailAccelLift * accel, -8f, 12f);
        float side = Mth.clamp(-p.tailTurn * yawRate, -p.tailSideMax, p.tailSideMax);
        // Vaiven relajado
        swayPhase = (swayPhase + dt * p.tailSwayRate * (1f + moving)) % 1f;
        side += p.tailSway * (1f - 0.7f * tense) * Mth.sin(swayPhase * Mth.TWO_PI);
        if (!standing) lift = sleeping ? p.tailLieLift : p.tailLieLift + 0.3f * lift;
        // Espantar moscas: quieta, pastando o tumbada despierta; casi nunca corriendo o con miedo
        if (swatNow && swatT < 0f && !sleeping) swatTimer = 0f;
        swatNow = false;
        if (!sleeping && !fear) {
            swatTimer -= dt * (moving > 0.5f ? 0.25f : sync.has(AnimSync.EATING) ? 1.4f : 1f);
            if (swatTimer <= 0f && swatT < 0f) {
                swatTimer = Mth.lerp(random.nextFloat(), p.tailSwatMin, p.tailSwatMax);
                swatT = 0f;
                swatSide = random.nextBoolean() ? 1f : -1f;
                if (random.nextFloat() < p.tailShiverChance) shiverT = 0.45f;
            }
        }
        if (swatT >= 0f) {
            swatT += dt;
            float u = swatT / p.tailSwatTime;
            if (u >= 1f) swatT = -1f;
            else {
                // Sale deprisa hacia el lado, vuelve y rebota un poco al otro
                float pulse = Mth.sin(u * Mth.PI) * (1f - 0.35f * u) - 0.25f * Mth.sin(u * Mth.TWO_PI) * u;
                side += swatSide * p.tailSwat * pulse;
                lift += p.tailSwatLift * Mth.sin(u * Mth.PI);
            }
        }
        if (shiverT > 0f) {
            shiverT -= dt;
            shiver = 0.012f * Math.max(0f, shiverT / 0.45f) * Mth.sin(lastTime * 75f);
        } else shiver = 0f;
        // La base la controla el animal (animo, latigazo, vaiven): muelle firme hacia su objetivo.
        float stiff = p.tailStiffness * (1f + tense), damp = p.tailDamping * (1f + 0.5f * tense);
        float baseLift = tailLiftS[0].update(lift * Mth.DEG_TO_RAD, stiff, damp, dt);
        float baseSide = tailSideS[0].update(side * Mth.DEG_TO_RAD, stiff, damp, dt);
        // El resto cuelga (0.40.0): pendulos encadenados con gravedad, el aire de la carrera, la inercia
        // de arrancar y frenar, la fuerza de los giros y un ondeo que crece con la velocidad.
        if (pendA.length != n) {
            pendA = new float[n]; pendAv = new float[n]; pendS = new float[n]; pendSv = new float[n];
        }
        float g = p.tailGravity, c = p.tailFreeDamping * (1f + 0.6f * tense);
        float drag = standing ? p.tailDragMax * Mth.DEG_TO_RAD * (1f - (float) Math.exp(-speed / Math.max(0.1f, p.tailDragSpeed))) : 0f;
        float turnPush = standing ? -p.tailTurnPush * yawRate * Math.min(1f, speed / 3f) * Mth.DEG_TO_RAD : 0f;
        float joint = p.tailJoint * Mth.DEG_TO_RAD;
        float lo = p.tailLiftMin * Mth.DEG_TO_RAD, hi = p.tailLiftMax * Mth.DEG_TO_RAD, sideMax = p.tailSideLimit * Mth.DEG_TO_RAD;
        float h = dt > 0f ? Math.min(dt, 1f / 30f) : 0f;
        int steps = h > 0f ? Math.max(1, (int) Math.ceil(dt / h)) : 0;
        float sub = steps > 0 ? dt / steps : 0f;
        float prevA = baseLift, prevS = baseSide;
        boolean single = n == 1;
        for (int i = single ? 0 : 1; i < n; i++) {
            for (int k = 0; k < steps; k++) {
                // Ondeo de la carrera: un empujon de lado y arriba que va por la cola con retraso
                float flutter = p.tailFlutter * moving * Mth.sin(lastTime * p.tailFlutterRate * Mth.TWO_PI - 1.3f * i);
                float accA = -g * Mth.sin(pendA[i] - drag) - c * pendAv[i] + g * p.tailInertia * accel * Mth.cos(pendA[i])
                        + 0.5f * flutter * Mth.DEG_TO_RAD * g;
                float accS = -g * Mth.sin(pendS[i] - turnPush) - c * pendSv[i] + flutter * Mth.DEG_TO_RAD * g;
                pendAv[i] += accA * sub;
                pendSv[i] += accS * sub;
                pendA[i] += pendAv[i] * sub;
                pendS[i] += pendSv[i] * sub;
            }
            // Limites: respecto al tramo anterior y respecto al cuerpo (no atraviesa el cuerpo ni las patas)
            float ref = single ? 0f : prevA, refS = single ? 0f : prevS;
            float a = Mth.clamp(pendA[i], Math.max(lo, ref - joint), Math.min(hi, ref + joint));
            float sd = Mth.clamp(pendS[i], Math.max(-sideMax, refS - joint), Math.min(sideMax, refS + joint));
            if (a != pendA[i]) { pendA[i] = a; pendAv[i] *= -0.2f; }
            if (sd != pendS[i]) { pendS[i] = sd; pendSv[i] *= -0.2f; }
            // Quieta no tiembla: lo que queda por debajo de una centesima de grado se apaga
            if (moving < 0.05f && Math.abs(pendAv[i]) < 2e-4f && Math.abs(pendSv[i]) < 2e-4f && Math.abs(pendA[i] - drag) < 2e-4f) pendAv[i] = pendSv[i] = 0f;
            prevA = a;
            prevS = sd;
        }
        if (single) {
            // Una sola pieza: la base la controla el animal y encima se suma una parte del colgar libre
            tailLift[0] = baseLift + p.tailSingleFree * pendA[0];
            tailSide[0] = baseSide + p.tailSingleFree * pendS[0];
        } else {
            tailLift[0] = baseLift;
            tailSide[0] = baseSide;
            float pa = baseLift, ps = baseSide;
            for (int i = 1; i < n; i++) {
                tailLift[i] = pendA[i] - pa;
                tailSide[i] = pendS[i] - ps;
                pa = pendA[i];
                ps = pendS[i];
            }
        }
    }

    /** Crin: se queda atras al girar y bota con la marcha; cada tramo sigue al anterior con retraso. */
    private void mane(AnimProfile p, float dt) {
        int n = p.maneBones.length;
        if (n == 0) return;
        if (maneSide.length != n) {
            maneSide = new float[n];
            maneS = new Spring[n];
            for (int i = 0; i < n; i++) maneS[i] = new Spring();
        }
        float side = Mth.clamp(-p.maneTurn * yawRate, -p.maneTurnMax, p.maneTurnMax);
        // Bote de la marcha: de lado a lado, una vez por ciclo de patas
        float bounce = Math.min(p.maneBounceMax, p.maneBounce * speed);
        if (bounce > 0f) side += bounce * Mth.sin(gaitPhase * Mth.TWO_PI);
        float prev = 0f;
        for (int i = 0; i < n; i++) {
            float soft = 1f / (1f + p.maneSoft * i);
            float a = maneS[i].update(prev + side * Mth.DEG_TO_RAD / n * (i + 1), p.maneStiffness * soft,
                    p.maneDamping * (float) Math.sqrt(soft), dt);
            maneSide[i] = a - prev;
            prev = a;
        }
    }

    private void lean(AnimProfile p, float dt) {
        float rollT = 0f;
        if (lying == Lying.STAND) {
            rollT = -p.leanTurn * yawRate * speed;
            // Girando parada tambien se ladea un poco hacia el giro.
            if (pivoting) rollT -= p.pivotLean * Mth.clamp(yawRate / Math.max(1f, p.turnRate * p.pivotRate), -1f, 1f);
            rollT = Mth.clamp(rollT, -p.leanMaxRoll, p.leanMaxRoll);
        }
        float pitchT = lying == Lying.STAND ? Mth.clamp(p.leanAccel * accel, -p.leanMaxPitch, p.leanMaxPitch) : 0f;
        // Reculando, el cuerpo se echa un poco hacia atras.
        if (lying == Lying.STAND) pitchT += retroLean * p.backwardLean;
        float lDamp = p.leanDamping * (1f - p.clumsyBalance * clumsy);
        modelRoll += leanRoll.update(rollT, p.leanStiffness, lDamp, dt);
        modelPitch += leanPitch.update(pitchT, p.leanStiffness, lDamp, dt);
    }

    // --- Torpeza de las crias ---------------------------------------------------------------------

    /**
     * Encima de todo lo demas: patas abiertas, pasos irregulares, tambaleo, tropezones, botes y
     * cabriolas al correr, golpe al tumbarse y patas temblando al levantarse. Todo escala con la
     * torpeza (que baja con la edad); con 0 no se llama.
     */
    private void clumsy(AnimProfile p, float dt, float t) {
        float c = clumsy;
        float k = 1f - (float) Math.exp(-dt * 6f);
        boolean standing = lying == Lying.STAND;
        walkWeight += ((standing && gait >= 0 ? 1f : 0f) - walkWeight) * k;
        standWeight += ((standing ? 1f : 0f) - standWeight) * k;
        boolean running = standing && gait >= 1;

        // Patas abiertas y pasos irregulares (zancada y altura de cada pata)
        float splay = c * p.clumsySplay * Mth.DEG_TO_RAD * standWeight;
        for (int i = 0; i < 4; i++) {
            float side = (i == 0 || i == 2) ? 1f : -1f;
            legSplay[i] = side * splay;
            legSwing[i] = 0f;
            strideJitter[i] = 1f + c * walkWeight * p.clumsyStride * noise(t * 1.3f, i + 1);
            extraLift[i] = c * walkWeight * p.clumsyLift * Math.max(0f, noise(t * 2.1f, i + 5));
            legOffset[i] += extraLift[i];
        }

        // Tambaleo: al paso del andar, y muy poco de pie
        float wob = walkWeight * p.clumsyWobble * Mth.sin(gaitPhase * Mth.TWO_PI) * (0.75f + 0.25f * noise(t * 0.9f, 9))
                + (1f - walkWeight) * standWeight * p.clumsyWobbleIdle * noise(t * 0.6f, 10);
        modelRoll += c * wob;

        // Tropezones al andar: una pata de delante se dobla, el cuerpo se hunde y se recupera
        if (standing && gait == 0) {
            stumbleTimer -= dt;
            if (stumbleTimer <= 0f) {
                stumbleTimer = Mth.lerp(random.nextFloat(), p.stumbleMin, p.stumbleMax);
                if (random.nextFloat() < c) {
                    stumbleLeg = random.nextInt(2);
                    stumble.kick(-13f);
                }
            }
        }
        float s = stumble.update(0f, 160f, 10f, dt);
        if (s != 0f) {
            modelDrop += s * p.stumbleDrop;
            modelPitch += s * p.stumblePitch;
            headPitch += s * 0.5f * p.stumblePitch * Mth.DEG_TO_RAD;
            legSwing[stumbleLeg] += s * p.stumbleKnee * Mth.DEG_TO_RAD;
            legOffset[stumbleLeg] -= s * p.stumbleDrop;
        }

        // Al correr: botes y, de vez en cuando, una cabriola (salto con coz)
        if (running) {
            jump = c * p.clumsyHop * Math.abs(Mth.sin(gaitPhase * Mth.TWO_PI));
            modelDrop += jump;
            caperTimer -= dt;
            if (caperTimer <= 0f) {
                caperTimer = Mth.lerp(random.nextFloat(), p.caperMin, p.caperMax);
                if (random.nextFloat() < c) {
                    caper.kick(9f);
                    caperSide = random.nextBoolean() ? 1f : -1f;
                }
            }
        }
        float q = Math.max(0f, caper.update(0f, 80f, 9f, dt));
        if (q > 0f) {
            modelDrop += q * p.caperJump;
            jump += q * p.caperJump;
            modelPitch -= q * p.caperPitch;
            modelRoll += q * 0.5f * p.caperPitch * caperSide;
            legSwing[2] -= q * p.caperKick * Mth.DEG_TO_RAD;
            legSwing[3] -= q * p.caperKick * Mth.DEG_TO_RAD;
            headPitch += q * 0.4f * p.caperPitch * Mth.DEG_TO_RAD;
        }

        // Golpe al dejarse caer
        modelDrop += thud.update(0f, 220f, 16f, dt);

        // Patas temblando al quedarse de pie
        if (shakyTimer > 0f) {
            shakyTimer -= dt;
            float amp = p.clumsyShaky * Mth.DEG_TO_RAD * Math.min(1f, shakyTimer / 0.6f);
            for (int i = 0; i < 4; i++) legSplay[i] += amp * Mth.sin(t * 55f + i * 1.7f);
            modelRoll += amp * Mth.RAD_TO_DEG * 0.3f * Mth.sin(t * 43f);
        }
    }

    /** Lo que tiene de cogiendo impulso, de en el aire y de subiendo las patas de atras (0 a 1). */
    private float gather, airborne, haul;
    private double takeOff = Double.NaN, highest;
    /** Cuanto le cuelgan las patas de atras ante la cara del bloque al que sube (0 a 1). */
    float hang;
    /** Cuanto cuenta para una cria que lo que pisa sea un bloque entero, y no una losa o una escalera (0 a 1). */
    float steep;

    /**
     * La cria ante un escalon: se agacha y lo mira antes de saltar, encoge las patas de delante en el aire,
     * se cae sobre ellas si no ha llegado y, ya arriba, patea con las de atras hasta subir la grupa.
     */
    private void struggle(LivingEntity entity, AnimSync sync, AnimProfile p, float dt, float t) {
        float c = clumsy;
        boolean ground = entity.onGround(), standing = lying == Lying.STAND && !entity.isInWater();
        boolean ready = standing && ground && speed < 0.6f && sync.has(AnimSync.CLIMBING) && !brink;
        gather = approach(gather, ready ? 1f : 0f, dt * (ready ? 4.5f : 9f));
        airborne = approach(airborne, standing && !ground && !dropping ? 1f : 0f, dt * 8f);
        if (!ground) {
            if (Double.isNaN(takeOff)) takeOff = highest = entity.yo;
            highest = Math.max(highest, entity.getY());
        } else if (!Double.isNaN(takeOff)) {
            // Ha caido: de un bloque, o en el mismo sitio del que salto
            boolean fell = highest - entity.getY() > 0.6;
            boolean failed = highest - takeOff > 0.15 && entity.getY() - takeOff < 0.3 && sync.has(AnimSync.CLIMBING);
            // Del salto ya cae el clip; aqui solo le tiemblan las patas
            if (standing && landing > 0f) shakyTimer = Math.max(shakyTimer, 0.35f * c);
            else if (standing && (fell || failed)) {
                stumbleLeg = random.nextInt(2);
                stumble.kick(-13f * c);
                shakyTimer = Math.max(shakyTimer, 0.5f * c);
            }
            takeOff = Double.NaN;
        }

        // Se agacha dos veces, midiendo el salto
        float g = c * gather * gather * (3f - 2f * gather), dip = g * (0.75f + 0.25f * Mth.sin(t * 11f));
        modelDrop -= dip * p.climbCrouch;
        headPitch -= g * p.climbHead * Mth.DEG_TO_RAD;

        boolean hanging = c > 0f && standing && !dropping && speed > 0.08f && sheer > 0.6f && frontY - hipY > 0.55;
        hang = approach(hang, hanging ? 1f : 0f, dt * 12f);
        steep = approach(steep, sheer > 0.6f ? 1f : 0f, dt * 8f);

        float tuck = c * airborne;
        legSwing[0] += tuck * 0.5f;
        legSwing[1] += tuck * 0.35f;

        // Las de delante arriba y las de atras abajo: patea, primero con una y luego con la otra
        float below = standing && ground ? Mth.clamp((float) (frontY - hindY - 0.25) / 0.5f, 0f, 1f) : 0f;
        haul = approach(haul, speed > 0.08f ? below : 0f, dt * 5f);
        float h = c * haul;
        if (h > 0f) {
            float beat = Mth.sin(t * 17f);
            for (int i = 2; i < 4; i++) {
                float up = Math.max(0f, i == 2 ? beat : -beat);
                legSwing[i] += h * 0.6f * (up - 1f) * p.climbKick * Mth.DEG_TO_RAD;
                extraLift[i] += h * up * 3f;
            }
            // Empuja con la cabeza por delante
            modelDrop -= h * 0.4f * p.climbCrouch;
            headPitch -= h * (0.5f + 0.3f * beat) * p.climbHead * Mth.DEG_TO_RAD;
        }
    }

    /** Ruido suave entre -1 y 1, distinto para cada animal y canal. */
    private float noise(float t, int channel) {
        float a = seed + channel * 1.731f;
        return (Mth.sin(t * 1.9f + a) + 0.6f * Mth.sin(t * 3.7f + a * 2.3f) + 0.3f * Mth.sin(t * 7.3f + a * 0.7f)) / 1.9f;
    }

    /**
     * La capa procedural ha fallado: se apaga para este animal (solo clips) y se avisa una vez.
     * Los clips siguen sonando.
     */
    public void fail(RuntimeException e) {
        if (!failed) dev.quickening.wildlife.QuickeningWildlifeMod.LOGGER.error("Capa procedural de animacion desactivada para un animal", e);
        failed = true;
        lod = LOD_CLIPS;
    }

    public float speed() {
        return speed;
    }

    /** Velocidad hacia delante (bloques/s; negativa al recular). */
    float forwardSpeed() {
        return speed * heading;
    }

    float acceleration() {
        return accel;
    }

    /** Si huye o acaba de asustarse. */
    boolean alarmed() {
        return hurry;
    }

    /** Punto del ciclo de pasos en el que va, de 0 a 1. */
    float gaitPhase() {
        return gaitPhase;
    }

    /** Segundos de la animacion del animal (para vaivenes). */
    float time() {
        return lastTime;
    }

    private static float approach(float v, float goal, float step) {
        return v < goal ? Math.min(goal, v + step) : Math.max(goal, v - step);
    }
}
