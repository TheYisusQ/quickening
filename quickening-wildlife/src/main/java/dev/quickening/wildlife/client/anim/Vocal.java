package dev.quickening.wildlife.client.anim;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Boca al mugir, balar o relinchar (0.31.0): cuando al cliente le llega el sonido de ambiente de un
 * animal animado, se apunta y el renderizador abre la mandibula con el sonido.
 *
 * <p>El sonido de ambiente lo decide el servidor y llega como sonido en una posicion (la del
 * animal). El cliente tambien tira su propio dado de sonido de ambiente dentro del tick de cada
 * entidad (no suena: no es del jugador); esos se descartan sabiendo si se esta dentro de un tick.
 *
 * <p>Desde la 0.39.0 tambien el escupitajo de la llama ({@code entity.llama.spit}, el de Minecraft y el
 * del comportamiento {@code spit} de Wildlife, que usa el mismo ataque): abre mas y mas deprisa.
 */
public final class Vocal {
    private Vocal() {}

    /** Tipos de sonido con boca. */
    public static final int AMBIENT = 1, SPIT = 2;

    private static final Map<Entity, Integer> PENDING = new WeakHashMap<>();
    private static int ticking;

    public static void init() {
        NeoForge.EVENT_BUS.addListener((EntityTickEvent.Pre e) -> { if (e.getEntity().level().isClientSide()) ticking++; });
        NeoForge.EVENT_BUS.addListener((EntityTickEvent.Post e) -> { if (e.getEntity().level().isClientSide()) ticking = Math.max(0, ticking - 1); });
        NeoForge.EVENT_BUS.addListener(Vocal::sound);
    }

    private static void sound(PlayLevelSoundEvent.AtPosition e) {
        if (!e.getLevel().isClientSide() || ticking > 0 || e.getSound() == null) return;
        String path = e.getSound().value().location().getPath();
        if (!path.startsWith("entity.")) return;
        int kind = path.equals("entity.llama.spit") ? SPIT : path.contains("ambient") ? AMBIENT : 0;
        if (kind == 0) return;
        var pos = e.getPosition();
        Animal best = null;
        double bestD = 0.25;
        for (Animal a : e.getLevel().getEntitiesOfClass(Animal.class, new AABB(pos, pos).inflate(0.5))) {
            double d = a.position().distanceToSqr(pos);
            if (d < bestD) { bestD = d; best = a; }
        }
        if (best != null) PENDING.put(best, kind);
    }

    /** El sonido con boca que el animal acaba de hacer ({@link #AMBIENT}, {@link #SPIT}; 0 si ninguno), y lo olvida. */
    static int take(Entity entity) {
        Integer k = PENDING.remove(entity);
        return k == null ? 0 : k;
    }
}
