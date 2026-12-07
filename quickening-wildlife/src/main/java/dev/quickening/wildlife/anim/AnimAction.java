package dev.quickening.wildlife.anim;

import java.util.Map;

/**
 * Lo que hace el animal, reducido a lo que importa para animarlo. Varias acciones del cerebro
 * caen en la misma (pastar, mordisquear y pastar con cuidado son {@link #GRAZE}).
 */
public enum AnimAction {
    NONE, IDLE, WANDER, GRAZE, DRINK, REST, SLEEP, ALERT, FLEE, SOCIAL, FOLLOW, PLAY, DEFEND, OTHER;

    /** Accion del cerebro ("espacio:nombre") -> categoria. Lo que no esta aqui es {@link #OTHER}. */
    private static final Map<String, AnimAction> BY_ID = Map.ofEntries(
            Map.entry("quickening:idle", IDLE),
            Map.entry("quickening:wander", WANDER),
            Map.entry("quickening:explore", WANDER),
            Map.entry("quickening:investigate", ALERT),
            Map.entry("quickening:drink", DRINK),
            Map.entry("quickening:rest", REST),
            Map.entry("quickening:sleep", SLEEP),
            Map.entry("quickening:flee", FLEE),
            Map.entry("quickening:socialize", SOCIAL),
            Map.entry("quickening:mate", SOCIAL),
            Map.entry("quickening:tempted", FOLLOW),
            Map.entry("quickening:follow_parent", FOLLOW),
            Map.entry("quickening:follow_leader", FOLLOW),
            Map.entry("quickening:defend", DEFEND),
            Map.entry("quickening_wildlife:graze", GRAZE),
            Map.entry("quickening_wildlife:graze_gentle", GRAZE),
            Map.entry("quickening_wildlife:nibble", GRAZE),
            Map.entry("quickening_wildlife:browse", GRAZE),
            // Hozar (cerdo) o picotear: el cerdo lo anima con su clip de hozar (rol "graze")
            Map.entry("quickening_wildlife:forage", GRAZE),
            Map.entry("quickening_wildlife:retreat", FLEE),
            Map.entry("quickening_wildlife:flee_zigzag", FLEE),
            Map.entry("quickening_wildlife:flee_dart", FLEE),
            Map.entry("quickening_wildlife:trail_leader", FOLLOW),
            Map.entry("quickening_wildlife:baby_play", PLAY),
            Map.entry("quickening_wildlife:watch", ALERT),
            Map.entry("quickening_wildlife:wary", ALERT),
            Map.entry("quickening_wildlife:loaf", IDLE),
            Map.entry("quickening_wildlife:stroll", WANDER),
            Map.entry("quickening_wildlife:bed_down", REST));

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
