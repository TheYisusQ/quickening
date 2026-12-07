package dev.quickening.api.perception;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.core.EcoMath;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * Memoria a corto plazo de una criatura. Tiene un numero fijo de huecos, asi que nunca crece ni
 * crea basura. Cada recuerdo pierde confianza con el tiempo (vida media) y, cuando la memoria esta
 * llena, un estimulo nuevo sustituye al recuerdo mas debil si es mas fuerte que el.
 */
public final class PerceptionMemory {
    /** Ticks por segundo de Minecraft. */
    private static final float TICKS_PER_SECOND = 20f;
    /** Por debajo de esta confianza un recuerdo cuenta como olvidado. */
    public static final float FORGET_THRESHOLD = 0.02f;

    private final Entry[] entries;
    private final float halfLifeSeconds;

    /**
     * @param capacity        cuantos recuerdos caben a la vez
     * @param halfLifeSeconds segundos en que un recuerdo pierde la mitad de su confianza
     */
    public PerceptionMemory(int capacity, float halfLifeSeconds) {
        if (capacity <= 0) throw new IllegalArgumentException("capacity debe ser mayor que 0");
        this.entries = new Entry[capacity];
        for (int i = 0; i < capacity; i++) entries[i] = new Entry();
        this.halfLifeSeconds = halfLifeSeconds;
    }

    /** Guarda o refresca un estimulo. Devuelve false si no habia sitio y era demasiado debil. */
    public boolean remember(Stimulus s) {
        return remember(s, halfLifeSeconds);
    }

    /**
     * Recuerda un lugar (agua, comida, refugio): dura mas que un recuerdo normal y, si ya recuerda
     * un lugar del mismo tipo a menos de {@code mergeRadius} bloques, lo actualiza en vez de ocupar
     * otro hueco. Asi un lago no llena la memoria con cada uno de sus bloques.
     *
     * @param halfLifeSeconds vida media de este recuerdo, normalmente varios minutos
     */
    public boolean rememberPlace(Stimulus s, float mergeRadius, float halfLifeSeconds) {
        double r2 = (double) mergeRadius * mergeRadius;
        for (Entry e : entries) {
            if (!e.used || !e.kind.equals(s.kind())) continue;
            double dx = e.x - s.x(), dy = e.y - s.y(), dz = e.z - s.z();
            if (dx * dx + dy * dy + dz * dz <= r2) {
                float current = confidence(e, s.gameTime());
                long key = e.sourceKey;
                e.set(s, Math.max(current, s.intensity()), halfLifeSeconds);
                e.sourceKey = key;
                return true;
            }
        }
        return remember(s, halfLifeSeconds);
    }

    /** Guarda o refresca un estimulo con una vida media propia (por ejemplo, el miedo). */
    public boolean remember(Stimulus s, float entryHalfLife) {
        long now = s.gameTime();
        Entry target = null;
        Entry weakest = null;
        float weakestConfidence = Float.MAX_VALUE;
        for (Entry e : entries) {
            if (e.used && e.sourceKey == s.sourceKey() && e.kind.equals(s.kind())) {
                target = e;
                break;
            }
            float c = e.used ? confidence(e, now) : -1f;
            if (c < weakestConfidence) {
                weakestConfidence = c;
                weakest = e;
            }
        }
        if (target == null) {
            if (weakest == null || weakestConfidence > s.intensity()) return false;
            weakest.set(s, s.intensity(), entryHalfLife);
            return true;
        }
        // Ya lo conociamos: se actualiza la posicion y se conserva la confianza mayor. Si la nueva
        // noticia es mas debil (un aviso oido de otro), se mantiene el sentido por el que se percibio.
        float current = confidence(target, now);
        Sense keptSense = current > s.intensity() ? target.sense : s.sense();
        target.set(s, Math.max(current, s.intensity()), Math.max(entryHalfLife, target.halfLife));
        target.sense = keptSense;
        return true;
    }

    /** Confianza actual de un recuerdo (0 a 1). */
    private float confidence(Entry e, long now) {
        if (!e.used) return 0f;
        float elapsedSeconds = Math.max(0L, now - e.lastTime) / TICKS_PER_SECOND;
        return e.intensity * EcoMath.halfLifeFactor(elapsedSeconds, e.halfLife);
    }

    /** El recuerdo mas fuerte de un tipo, si queda alguno sin olvidar. */
    public Optional<Memory> strongest(EcoId kind, long now) {
        Entry best = null;
        float bestConfidence = FORGET_THRESHOLD;
        for (Entry e : entries) {
            if (!e.used || !e.kind.equals(kind)) continue;
            float c = confidence(e, now);
            if (c > bestConfidence) {
                bestConfidence = c;
                best = e;
            }
        }
        return best == null ? Optional.empty() : Optional.of(best.toMemory(bestConfidence));
    }

    /** Confianza del recuerdo mas fuerte de un tipo, o 0. Sin crear objetos: util en consideraciones. */
    public float strongestConfidence(EcoId kind, long now) {
        float best = 0f;
        for (Entry e : entries) {
            if (e.used && e.kind.equals(kind)) best = Math.max(best, confidence(e, now));
        }
        return best < FORGET_THRESHOLD ? 0f : best;
    }

    /** Cuantos recuerdos vivos hay de un tipo. */
    public int count(EcoId kind, long now) {
        int n = 0;
        for (Entry e : entries) {
            if (e.used && e.kind.equals(kind) && confidence(e, now) >= FORGET_THRESHOLD) n++;
        }
        return n;
    }

    /** Recorre los recuerdos vivos. */
    public void forEach(long now, Consumer<Memory> action) {
        for (Entry e : entries) {
            if (!e.used) continue;
            float c = confidence(e, now);
            if (c >= FORGET_THRESHOLD) action.accept(e.toMemory(c));
        }
    }

    /** Libera los huecos de recuerdos ya olvidados. */
    public void prune(long now) {
        for (Entry e : entries) {
            if (e.used && confidence(e, now) < FORGET_THRESHOLD) e.used = false;
        }
    }

    /** Confianza del recuerdo de un tipo y un origen concretos, o 0. */
    public float confidenceOf(EcoId kind, long sourceKey, long now) {
        for (Entry e : entries) {
            if (e.used && e.sourceKey == sourceKey && e.kind.equals(kind)) {
                float c = confidence(e, now);
                return c < FORGET_THRESHOLD ? 0f : c;
            }
        }
        return 0f;
    }

    /** Olvida el recuerdo de un tipo y un origen concretos. */
    public void forget(EcoId kind, long sourceKey) {
        for (Entry e : entries) {
            if (e.used && e.sourceKey == sourceKey && e.kind.equals(kind)) e.used = false;
        }
    }

    /** Olvida todo lo que venga de un origen (por ejemplo, una entidad que ha muerto). */
    public void forgetSource(long sourceKey) {
        for (Entry e : entries) {
            if (e.used && e.sourceKey == sourceKey) e.used = false;
        }
    }

    public void clear() {
        for (Entry e : entries) e.used = false;
    }

    public int capacity() {
        return entries.length;
    }

    /** Copia de solo lectura de un recuerdo, con su confianza en el momento de la consulta. */
    public record Memory(EcoId kind, long sourceKey, Sense sense, double x, double y, double z,
                         float confidence, long lastTime) {
    }

    private static final class Entry {
        boolean used;
        EcoId kind;
        long sourceKey;
        Sense sense;
        double x, y, z;
        float intensity;
        long lastTime;
        float halfLife;

        void set(Stimulus s, float newIntensity, float newHalfLife) {
            halfLife = newHalfLife;
            used = true;
            kind = s.kind();
            sourceKey = s.sourceKey();
            sense = s.sense();
            x = s.x();
            y = s.y();
            z = s.z();
            intensity = EcoMath.clamp01(newIntensity);
            lastTime = s.gameTime();
        }

        Memory toMemory(float confidence) {
            return new Memory(kind, sourceKey, sense, x, y, z, confidence, lastTime);
        }
    }
}
