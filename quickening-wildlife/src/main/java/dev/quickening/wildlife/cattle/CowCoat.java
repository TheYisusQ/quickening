package dev.quickening.wildlife.cattle;

import dev.quickening.api.genetics.Alleles;

/**
 * El aspecto que dan a una vaca sus genes: color, dibujo y cuernos. Que copia manda sigue a la
 * genetica real, simplificada.
 */
public record CowCoat(Color color, Pattern pattern, boolean horned) {
    public enum Color { NEGRO, MARRON, CAFE_CLARO, ROJO, GRIS, ROJO_CLARO, CREMA }

    public enum Pattern { CARA_BLANCA, LISO, MANCHAS }

    /** Nombres de los genes y de sus variantes en los JSON de las razas. */
    public static final String EXTENSION = "extension", DILUTION = "dilution", FAWN = "fawn", PATTERN = "pattern", HORNS = "horns";

    public static CowCoat of(Alleles genes) {
        return new CowCoat(color(genes), pattern(genes), genes.count(HORNS, "polled") == 0);
    }

    /** Uno cualquiera, para vacas sin razas: las comunes salen mas. */
    public static CowCoat random(int seed) {
        int n = Math.floorMod(seed * 31, 100);
        Color color = n < 34 ? Color.NEGRO : n < 58 ? Color.MARRON : n < 78 ? Color.ROJO : n < 92 ? Color.CAFE_CLARO : Color.CREMA;
        int d = Math.floorMod(seed / 100, 100);
        return new CowCoat(color, d < 60 ? Pattern.MANCHAS : d < 88 ? Pattern.LISO : Pattern.CARA_BLANCA, true);
    }

    /** El negro manda sobre el pardo y el pardo sobre el rojo; charolais aclara, con dos copias del todo. */
    private static Color color(Alleles genes) {
        Color base = genes.count(EXTENSION, "black") > 0 ? Color.NEGRO
                : genes.count(EXTENSION, "red") == 2 ? Color.ROJO
                : genes.count(FAWN, "fawn") == 2 ? Color.CAFE_CLARO : Color.MARRON;
        return switch (genes.count(DILUTION, "charolais")) {
            case 0 -> base;
            case 1 -> switch (base) {
                case NEGRO -> Color.GRIS;
                case CAFE_CLARO -> Color.CREMA;
                default -> Color.ROJO_CLARO;
            };
            default -> Color.CREMA;
        };
    }

    /** La cara blanca manda sobre el liso y el liso sobre las manchas. */
    private static Pattern pattern(Alleles genes) {
        if (genes.count(PATTERN, "hereford") > 0) return Pattern.CARA_BLANCA;
        return genes.count(PATTERN, "piebald") == 2 ? Pattern.MANCHAS : Pattern.LISO;
    }
}
