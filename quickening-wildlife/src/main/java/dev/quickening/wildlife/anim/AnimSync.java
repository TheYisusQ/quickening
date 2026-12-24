package dev.quickening.wildlife.anim;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Resumen del cerebro que el cliente necesita para animar: lo calcula el servidor
 * ({@link AnimTracker}) y viaja en un attachment sincronizado, solo cuando cambia.
 *
 * @param action     accion actual como numero corto ({@link AnimAction#code()})
 * @param alert      nivel de alerta 0-3
 * @param flags      {@link #LYING}, {@link #SLEEPING}, {@link #EATING}
 * @param lookEntity id de la entidad a la que mira, o -1
 * @param lookPos    posicion a la que mira (BlockPos.asLong), o {@link #NO_POS}
 * @param growth     cuanto ha crecido una cria, de 0 (recien nacida) a {@link #GROWN} (adulta), a
 *                   saltos, para que solo se envie unas pocas veces mientras crece
 */
public record AnimSync(byte action, byte alert, byte flags, int lookEntity, long lookPos, byte growth) {
    public static final byte LYING = 1, SLEEPING = 2, EATING = 4;
    /** Gestos de la llama (0.41.0): orejas pegadas atras, nariz arriba avisando, mal sabor de boca. */
    public static final byte ANGRY = 8, WARN = 16, SOUR = 32;
    /** Una cria coge impulso para subir o bajar un bloque, o lo esta intentando (0.41.0). */
    public static final byte CLIMBING = 64;
    public static final long NO_POS = Long.MIN_VALUE;
    public static final byte GROWN = 15;
    public static final AnimSync NONE = new AnimSync((byte) 0, (byte) 0, (byte) 0, -1, NO_POS, GROWN);

    public static final StreamCodec<ByteBuf, AnimSync> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, AnimSync::action,
            ByteBufCodecs.BYTE, AnimSync::alert,
            ByteBufCodecs.BYTE, AnimSync::flags,
            ByteBufCodecs.VAR_INT, s -> s.lookEntity() + 1,
            ByteBufCodecs.VAR_LONG, AnimSync::lookPos,
            ByteBufCodecs.BYTE, AnimSync::growth,
            (a, al, f, e, p, g) -> new AnimSync(a, al, f, e - 1, p, g));

    public boolean has(byte flag) {
        return (flags & flag) != 0;
    }

    /** Lo que le falta por crecer: 1 recien nacida, 0 adulta. */
    public float youth() {
        return 1f - Math.min(growth, GROWN) / (float) GROWN;
    }

    public AnimAction actionKind() {
        return AnimAction.byCode(action);
    }
}
