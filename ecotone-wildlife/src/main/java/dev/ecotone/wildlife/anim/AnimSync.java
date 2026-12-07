package dev.ecotone.wildlife.anim;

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
 */
public record AnimSync(byte action, byte alert, byte flags, int lookEntity, long lookPos) {
    public static final byte LYING = 1, SLEEPING = 2, EATING = 4;
    public static final long NO_POS = Long.MIN_VALUE;
    public static final AnimSync NONE = new AnimSync((byte) 0, (byte) 0, (byte) 0, -1, NO_POS);

    public static final StreamCodec<ByteBuf, AnimSync> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, AnimSync::action,
            ByteBufCodecs.BYTE, AnimSync::alert,
            ByteBufCodecs.BYTE, AnimSync::flags,
            ByteBufCodecs.VAR_INT, s -> s.lookEntity() + 1,
            ByteBufCodecs.VAR_LONG, AnimSync::lookPos,
            (a, al, f, e, p) -> new AnimSync(a, al, f, e - 1, p));

    public boolean has(byte flag) {
        return (flags & flag) != 0;
    }

    public AnimAction actionKind() {
        return AnimAction.byCode(action);
    }
}
