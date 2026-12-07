package dev.quickening.api.brain;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.core.EcoRegistry;
import dev.quickening.api.decision.DecisionContext;
import dev.quickening.api.decision.UtilityReasoner;
import dev.quickening.api.need.NeedState;
import dev.quickening.api.need.NeedType;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.Stimulus;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.personality.Personality;
import dev.quickening.api.species.SpeciesProfile;

import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * El cerebro de una criatura: une especie, necesidades, memoria y personalidad, y decide que hacer.
 *
 * <p>No sabe nada de Minecraft. La capa del juego le pasa lo que la criatura percibe
 * ({@link #perceive}), le pide que piense cuando le toca ({@link #think}) y ejecuta la accion
 * elegida ({@link #currentActionId()}).
 *
 * <p>Las necesidades se actualizan solo al pensar, con el tiempo real transcurrido. Asi una
 * criatura lejana que piensa poco no gasta nada entre medias y aun asi tiene hambre al volver.
 */
public final class EcoBrain {
    private static final float TICKS_PER_SECOND = 20f;
    /** Tope de tiempo acumulado por actualizacion, para que una criatura descargada no "envejezca" de golpe. */
    private static final float MAX_CATCH_UP_SECONDS = 600f;

    private final SpeciesProfile species;
    private final NeedState needs;
    private final PerceptionMemory memory;
    private Personality personality;

    private UtilityReasoner.Decision current;
    private long currentSince = -1L;
    private long lastUpdateTick = -1L;
    /** Temporizador libre para el comportamiento en curso. Vuelve a 0 al cambiar de accion. */
    private long actionTimer;
    /** Tick en que termino por ultima vez cada accion (no se guarda en disco). */
    private final Map<EcoId, Long> lastEnded = new java.util.HashMap<>();

    public EcoBrain(SpeciesProfile species, NeedState needs, PerceptionMemory memory, Personality personality) {
        this.species = species;
        this.needs = needs;
        this.memory = memory;
        this.personality = personality;
    }

    /** Crea un cerebro nuevo para un individuo de la especie, con personalidad aleatoria. */
    public static EcoBrain create(SpeciesProfile species, EcoRegistry<NeedType> needRegistry, RandomGenerator rng) {
        NeedState needs = new NeedState(needRegistry);
        for (Map.Entry<EcoId, Float> e : species.needRateMultipliers().entrySet()) {
            needs.setRateMultiplier(e.getKey(), e.getValue());
        }
        PerceptionMemory memory = new PerceptionMemory(species.perception().memoryCapacity(),
                species.perception().memoryHalfLifeSeconds());
        Personality personality = Personality.random(rng, species.personalitySpread());
        return new EcoBrain(species, needs, memory, personality);
    }

    /** Anota algo percibido. */
    public void perceive(Stimulus stimulus) {
        if (StimulusKinds.THREAT.equals(stimulus.kind())) {
            memory.remember(stimulus, species.perception().threatHalfLifeSeconds());
        } else {
            memory.remember(stimulus);
        }
    }

    /**
     * Actualiza necesidades y elige accion.
     *
     * @return la decision tomada, o null si no hay ninguna accion que merezca la pena (quedarse quieta)
     */
    public UtilityReasoner.Decision think(DecisionContext context) {
        long now = context.gameTime();
        updateNeeds(now);
        memory.prune(now);
        EcoId currentId = currentActionId();
        UtilityReasoner.Decision decision = UtilityReasoner.INSTANCE.choose(species.actions(), context, currentId);
        EcoId newId = decision == null ? null : decision.id();
        if (newId == null ? currentId != null : !newId.equals(currentId)) {
            if (currentId != null) lastEnded.put(currentId, now);
            currentSince = now;
            actionTimer = 0L;
        }
        current = decision;
        return decision;
    }

    /** Hace avanzar las necesidades hasta el tick dado. Se llama solo al pensar. */
    public void updateNeeds(long now) {
        if (lastUpdateTick >= 0L && now > lastUpdateTick) {
            float seconds = Math.min((now - lastUpdateTick) / TICKS_PER_SECOND, MAX_CATCH_UP_SECONDS);
            needs.tick(seconds);
        }
        lastUpdateTick = now;
    }

    /** Termina la accion actual (porque se completo o fallo). En el proximo pensamiento elegira otra. */
    public void finishCurrentAction(long now) {
        if (current != null) {
            lastEnded.put(current.id(), now);
            current = null;
            currentSince = now;
            actionTimer = 0L;
        }
    }

    /**
     * Segundos desde que termino por ultima vez una accion, o {@link Float#MAX_VALUE} si no la ha
     * hecho nunca (desde que se cargo). Sirve para que algo no se repita sin parar.
     */
    public float secondsSince(EcoId action, long now) {
        Long t = lastEnded.get(action);
        return t == null ? Float.MAX_VALUE : Math.max(0L, now - t) / TICKS_PER_SECOND;
    }

    public EcoId currentActionId() {
        return current == null ? null : current.id();
    }

    public UtilityReasoner.Decision currentDecision() {
        return current;
    }

    /** Ticks que lleva con la accion actual. */
    public long ticksInCurrentAction(long now) {
        return currentSince < 0L ? 0L : now - currentSince;
    }

    /**
     * Temporizador del comportamiento en curso: cada comportamiento lo usa como quiera (por ejemplo,
     * el tick en que termina de comer). Vale 0 cada vez que empieza una accion nueva.
     */
    public long actionTimer() {
        return actionTimer;
    }

    public void setActionTimer(long value) {
        this.actionTimer = value;
    }

    public SpeciesProfile species() {
        return species;
    }

    public NeedState needs() {
        return needs;
    }

    public PerceptionMemory memory() {
        return memory;
    }

    public Personality personality() {
        return personality;
    }

    public void setPersonality(Personality personality) {
        this.personality = personality;
    }

    /** Ultimo tick en que se actualizaron las necesidades (-1 si nunca). Para guardar en disco. */
    public long lastUpdateTick() {
        return lastUpdateTick;
    }

    public void setLastUpdateTick(long tick) {
        this.lastUpdateTick = tick;
    }
}
