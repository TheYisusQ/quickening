package dev.quickening.wildlife.client.anim;

/** Muelle amortiguado de una dimension: sigue a un objetivo con inercia y sin saltos. */
public final class Spring {
    public float value, velocity;

    /** Avanza {@code dt} segundos hacia {@code target}. */
    public float update(float target, float stiffness, float damping, float dt) {
        // Pasos cortos: estable aunque baje la tasa de fotogramas.
        while (dt > 0f) {
            float h = Math.min(dt, 1f / 60f);
            float accel = stiffness * (target - value) - damping * velocity;
            velocity += accel * h;
            value += velocity * h;
            dt -= h;
        }
        // Proteccion: un valor no finito no puede quedarse pegado (ni congelar el dibujo).
        if (!Float.isFinite(value) || !Float.isFinite(velocity)) {
            value = Float.isFinite(target) ? target : 0f;
            velocity = 0f;
        }
        return value;
    }

    /** Un empujon: cambia la velocidad de golpe. */
    public void kick(float impulse) {
        if (Float.isFinite(impulse)) velocity += impulse;
    }

    public void snap(float v) {
        value = v;
        velocity = 0f;
    }
}
