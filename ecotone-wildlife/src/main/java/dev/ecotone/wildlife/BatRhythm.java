package dev.ecotone.wildlife;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Ritmo del murcielago: de dia busca un techo y duerme colgado; al anochecer sale a cazar insectos.
 *
 * <p>El murcielago de Minecraft no usa rutas ni cerebro: vuela con su propio codigo y se cuelga del
 * techo al azar. Ecotone no lo mueve; solo le marca el horario, que es lo que lo hace parecer un
 * murcielago de verdad. Sigue despertandose si un jugador se le acerca, como siempre.
 */
public final class BatRhythm {
    private BatRhythm() {}

    /** Cada cuantos ticks se revisa a cada murcielago. */
    private static final int CHECK_EVERY = 20;
    /** Hasta cuantos bloques por encima busca un techo. */
    private static final int CEILING_SEARCH = 8;

    static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Bat bat)) return;
        Level level = bat.level();
        if (level.isClientSide() || (level.getGameTime() + bat.getId()) % CHECK_EVERY != 0) return;

        float dayTime = Math.floorMod(level.getDefaultClockTime(), 24000L) / 24000f;
        // 0 amanecer, 0,25 mediodia, 0,5 atardecer. Duerme mas o menos desde que amanece hasta un
        // poco antes del atardecer.
        boolean daytime = dayTime > 0.02f && dayTime < 0.46f;
        var random = bat.getRandom();
        if (daytime && !bat.isResting()) {
            BlockPos above = bat.blockPosition().above();
            if (level.getBlockState(above).isRedstoneConductor(level, above)) {
                bat.setResting(true);
                return;
            }
            // Busca un techo encima (hasta 8 bloques) y vuela justo debajo de el.
            BlockPos.MutableBlockPos cursor = bat.blockPosition().mutable();
            for (int i = 0; i < CEILING_SEARCH; i++) {
                cursor.move(0, 1, 0);
                if (level.getBlockState(cursor).isRedstoneConductor(level, cursor)) {
                    bat.targetPosition = cursor.below().immutable();
                    break;
                }
                if (!level.getBlockState(cursor).isAir()) break;
            }
        } else if (!daytime && bat.isResting() && random.nextInt(2) == 0) {
            // Se descuelga y baja a volar; si no, Minecraft lo volveria a colgar enseguida.
            bat.setResting(false);
            bat.targetPosition = bat.blockPosition().offset(random.nextInt(9) - 4, -3 - random.nextInt(3), random.nextInt(9) - 4);
        }
    }
}
