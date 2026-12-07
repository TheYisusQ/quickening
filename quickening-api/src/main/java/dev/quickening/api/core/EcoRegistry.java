package dev.quickening.api.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Registro sencillo con indices densos. Cada entrada recibe un indice fijo (0, 1, 2...) para que el
 * motor guarde valores en arrays en vez de mapas, que es mucho mas rapido con miles de criaturas.
 *
 * <p>Se registra todo durante la carga y luego se congela con {@link #freeze()}. A partir de ahi los
 * indices no cambian.
 */
public final class EcoRegistry<T extends Keyed> {
    private final String name;
    private final List<T> byIndex = new ArrayList<>();
    private final Map<EcoId, Integer> indexById = new HashMap<>();
    private volatile boolean frozen;

    public EcoRegistry(String name) {
        this.name = name;
    }

    public synchronized T register(T entry) {
        if (frozen) {
            throw new IllegalStateException("El registro '" + name + "' ya esta congelado; no se puede anadir " + entry.id());
        }
        if (indexById.containsKey(entry.id())) {
            throw new IllegalArgumentException("Id duplicado en '" + name + "': " + entry.id());
        }
        indexById.put(entry.id(), byIndex.size());
        byIndex.add(entry);
        return entry;
    }

    public void freeze() {
        frozen = true;
    }

    public boolean isFrozen() {
        return frozen;
    }

    /** Indice denso de la entrada, o -1 si no existe. */
    public int indexOf(EcoId id) {
        Integer i = indexById.get(id);
        return i == null ? -1 : i;
    }

    public int indexOf(T entry) {
        return indexOf(entry.id());
    }

    public T byIndex(int index) {
        return byIndex.get(index);
    }

    public Optional<T> get(EcoId id) {
        int i = indexOf(id);
        return i < 0 ? Optional.empty() : Optional.of(byIndex.get(i));
    }

    public T getOrThrow(EcoId id) {
        return get(id).orElseThrow(() -> new IllegalArgumentException("No existe '" + id + "' en el registro '" + name + "'"));
    }

    public int size() {
        return byIndex.size();
    }

    public List<T> entries() {
        return Collections.unmodifiableList(byIndex);
    }

    public String name() {
        return name;
    }
}
