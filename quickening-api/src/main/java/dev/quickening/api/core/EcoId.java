package dev.quickening.api.core;

import java.util.Objects;

/**
 * Identificador con espacio de nombres, como {@code quickening:hunger}. Equivale a los identificadores
 * de Minecraft, pero no depende de ellos para que el nucleo sea Java puro.
 */
public record EcoId(String namespace, String path) implements Comparable<EcoId> {
    public static final String DEFAULT_NAMESPACE = "quickening";

    public EcoId {
        Objects.requireNonNull(namespace, "namespace");
        Objects.requireNonNull(path, "path");
        if (!isValidNamespace(namespace)) {
            throw new IllegalArgumentException("Espacio de nombres no valido: " + namespace);
        }
        if (!isValidPath(path)) {
            throw new IllegalArgumentException("Ruta no valida: " + path);
        }
    }

    /** Crea un id en el espacio de nombres de Quickening. */
    public static EcoId of(String path) {
        return new EcoId(DEFAULT_NAMESPACE, path);
    }

    public static EcoId of(String namespace, String path) {
        return new EcoId(namespace, path);
    }

    /** Lee {@code "ns:ruta"}. Sin dos puntos, usa el espacio de nombres de Quickening. */
    public static EcoId parse(String text) {
        int colon = text.indexOf(':');
        return colon < 0 ? of(text) : new EcoId(text.substring(0, colon), text.substring(colon + 1));
    }

    private static boolean isValidNamespace(String s) {
        if (s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.')) return false;
        }
        return true;
    }

    private static boolean isValidPath(String s) {
        if (s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.' || c == '/')) return false;
        }
        return true;
    }

    @Override
    public int compareTo(EcoId o) {
        int c = namespace.compareTo(o.namespace);
        return c != 0 ? c : path.compareTo(o.path);
    }

    @Override
    public String toString() {
        return namespace + ':' + path;
    }
}
