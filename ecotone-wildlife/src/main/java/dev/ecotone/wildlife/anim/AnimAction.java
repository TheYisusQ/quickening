package dev.ecotone.wildlife.anim;

import java.util.Map;

/**
 * Lo que hace el animal, reducido a lo que importa para animarlo. Varias acciones del cerebro
 * caen en la misma (pastar, mordisquear y pastar con cuidado son {@link #GRAZE}).
 */
public enum AnimAction {
    NONE, IDLE, WANDER, GRAZE, DRINK, REST, SLEEP, ALERT, FLEE, SOCIAL, FOLLOW, PLAY, DEFEND, OTHER;

    /** Accion del cerebro ("espacio:nombre") -> categoria. Lo que no esta aqui es {@link #OTHER}. */
    private static final Map<String, AnimAction> BY_ID = Map.ofEntries(
            Map.entry("ecotone:idle", IDLE),
            Map.entry("ecotone:wander", WANDER),
            Map.entry("ecotone:explore", WANDER),
            Map.entry("ecotone:investigate", ALERT),
            Map.entry("ecotone:drink", DRINK),
            Map.entry("ecotone:rest", REST),
            Map.entry("ecotone:sleep", SLEEP),
            Map.entry("ecotone:flee", FLEE),
            Map.entry("ecotone:socialize", SOCIAL),
            Map.entry("ecotone:mate", SOCIAL),
            Map.entry("ecotone:tempted", FOLLOW),
            Map.entry("ecotone:follow_parent", FOLLOW),
            Map.entry("ecotone:follow_leader", FOLLOW),
            Map.entry("ecotone:defend", DEFEND),
            Map.entry("ecotone_wildlife:graze", GRAZE),
            Map.entry("ecotone_wildlife:graze_gentle", GRAZE),
            Map.entry("ecotone_wildlife:nibble", GRAZE),
            Map.entry("ecotone_wildlife:browse", GRAZE),
            Map.entry("ecotone_wildlife:retreat", FLEE),
            Map.entry("ecotone_wildlife:flee_zigzag", FLEE),
            Map.entry("ecotone_wildlife:flee_dart", FLEE),
            Map.entry("ecotone_wildlife:trail_leader", FOLLOW),
            Map.entry("ecotone_wildlife:baby_play", PLAY),
            Map.entry("ecotone_wildlife:watch", ALERT),
            Map.entry("ecotone_wildlife:wary", ALERT),
            Map.entry("ecotone_wildlife:loaf", IDLE),
            Map.entry("ecotone_wildlife:stroll", WANDER),
            Map.entry("ecotone_wildlife:bed_down", REST));

    private static final AnimAction[] VALUES = values();

    public static AnimAction of(String id) {
        if (id == null) return NONE;
        return BY_ID.getOrDefault(id, OTHER);
    }

    public byte code() {
        return (byte) ordinal();
    }

    public static AnimAction byCode(byte code) {
        return code >= 0 && code < VALUES.length ? VALUES[code] : NONE;
    }
}
