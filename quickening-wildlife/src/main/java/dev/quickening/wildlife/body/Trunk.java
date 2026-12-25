package dev.quickening.wildlife.body;

import net.minecraft.util.Mth;

/**
 * El cuerpo de un animal cuya caja de Minecraft esta en las patas de delante. El resto las sigue como un
 * remolque: la grupa va por donde tiran de ella, y si ahi hay bloques, el cuerpo se queda en el giro libre
 * mas cercano. Va igual en el servidor y en el cliente, a partir de la posicion y del giro que comparten.
 */
public final class Trunk {
    /** Si el cuerpo cabe con ese giro (grados). */
    public interface Room {
        boolean fits(float yaw);

        /** Si cabe sin contar los escalones que se pueden subir o bajar. */
        default boolean overSteps(float yaw) {
            return fits(yaw);
        }
    }

    /** Lo mas que se separa el cuerpo de hacia donde anda, y lo que gira de mas para ponerse recto, por tic. */
    static final float MAX_BEND = 50f, STRAIGHTEN = 1.5f;
    /** Parado: a partir de que angulo gira, hasta cual y a que velocidad (grados y grados por tic). */
    static final float TURN_FROM = 35f, TURN_TO = 4f, TURN = 3.2f;
    /** Tics con la cabeza al limite hasta que el cuerpo acompana, y ese limite. */
    static final int GAZE_TICKS = 24;
    static final float GAZE = 68f;
    /** Lo mas que gira en un tic. */
    static final float MAX_TURN = 14f;
    /** De cuanto en cuanto se busca un giro libre, y hasta donde. */
    static final float SEARCH = 6f, SEARCH_MAX = 120f;
    /** Andando tan recto como esto, lo que toca la grupa es el escalon por el que acaban de pasar las patas de delante. */
    static final float ALONG = 15f;

    private float yaw = Float.NaN;
    private boolean turning, toGaze, onStep;
    private int gazing, rest;

    public float yaw() {
        return yaw;
    }

    /** Vuelve a empezar mirando hacia ahi (al aparecer o tras un salto de sitio). */
    public void reset(float to, Room room) {
        yaw = free(to, to, room);
        turning = onStep = false;
        gazing = 0;
    }

    /**
     * Un tic.
     *
     * @param dx,dz  lo que han avanzado las patas de delante (bloques)
     * @param facing hacia donde anda
     * @param head   hacia donde mira la cabeza
     * @param length de las patas de delante a las de atras (bloques)
     */
    public float tick(double dx, double dz, float facing, float head, double length, boolean still, Room room) {
        if (Float.isNaN(yaw)) reset(facing, room);
        double moved = Math.sqrt(dx * dx + dz * dz);
        float want = yaw;
        boolean along = false;
        if (moved > 0.004) {
            turning = false;
            gazing = 0;
            // La grupa se queda donde estaba, menos lo que tira de ella el cuerpo
            double rad = yaw * Mth.DEG_TO_RAD, bx = -Math.sin(rad) * length + dx, bz = Math.cos(rad) * length + dz;
            want = (float) (Mth.atan2(bz, bx) * Mth.RAD_TO_DEG) - 90f;
            // De paso, da pasos de lado para ponerse recta
            float bend = Mth.wrapDegrees(facing - want);
            along = Math.abs(bend) < ALONG;
            float more = Math.min(Math.abs(bend), STRAIGHTEN * (float) Math.min(1, moved / 0.08));
            more = Math.max(more, Math.abs(bend) - MAX_BEND);
            // Una cria que retrocede junto a una pared, sin sitio para darse la vuelta por ese lado, va hacia atras sin torcerse
            if (length < 1 && Math.abs(bend) > 100 && !room.fits(yaw + Math.copySign(8f, bend))) want = yaw;
            else want += Math.copySign(more, bend);
        } else if (!still) {
            float off = Mth.wrapDegrees(facing - yaw), look = Mth.wrapDegrees(head - yaw);
            gazing = Math.abs(look) > GAZE ? gazing + 1 : 0;
            if (!turning && Math.abs(off) > TURN_FROM) {
                turning = true;
                toGaze = false;
            } else if (!turning && gazing > GAZE_TICKS) {
                turning = true;
                toGaze = true;
            }
            if (turning) {
                float left = toGaze ? look : off;
                if (Math.abs(left) < (toGaze ? TURN_FROM : TURN_TO)) turning = false;
                else want = yaw + Math.copySign(Math.min(Math.abs(left), TURN), left);
            }
        }
        // Quieta del todo, basta con mirar de vez en cuando si le han puesto un bloque
        if (want == yaw && ++rest % 10 != 0) return yaw;
        want = yaw + Mth.clamp(Mth.wrapDegrees(want - yaw), -MAX_TURN, MAX_TURN);
        // Un escalon no la aparta: ni al cruzarlo ni si se para encima
        onStep = !room.fits(want) && (along || onStep) && room.overSteps(want);
        float to = onStep ? want : free(want, yaw, room);
        if (to != want && moved <= 0.004) turning = false;
        yaw = Mth.wrapDegrees(yaw + Mth.clamp(Mth.wrapDegrees(to - yaw), -MAX_TURN, MAX_TURN));
        return yaw;
    }

    /** El giro libre mas cercano a {@code want}, empezando a buscar hacia donde estaba; si no hay, {@code want}. */
    private static float free(float want, float was, Room room) {
        if (room.fits(want)) return want;
        float side = Mth.wrapDegrees(was - want) >= 0f ? 1f : -1f;
        if (was != want && room.fits(was) && Math.abs(Mth.wrapDegrees(was - want)) <= SEARCH) return was;
        for (float a = SEARCH; a <= SEARCH_MAX; a += SEARCH) {
            if (room.fits(want + side * a)) return want + side * a;
            if (room.fits(want - side * a)) return want - side * a;
        }
        return want;
    }
}
