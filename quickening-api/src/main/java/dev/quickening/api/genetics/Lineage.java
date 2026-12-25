package dev.quickening.api.genetics;

import org.jspecify.annotations.Nullable;

/**
 * De donde viene un individuo: sus razas, sus genes de aspecto y su sexo.
 *
 * @param seed numero propio, para dibujos que varian de uno a otro (la forma de las manchas...)
 * @param sex  su sexo, o null si su especie no lo distingue
 */
public record Lineage(Ancestry ancestry, Alleles alleles, long seed, @Nullable Sex sex) {
    public Lineage withSex(@Nullable Sex value) {
        return new Lineage(ancestry, alleles, seed, value);
    }

    public Lineage withBreeds(Ancestry breeds, Alleles looks) {
        return new Lineage(breeds, looks, seed, sex);
    }
}
