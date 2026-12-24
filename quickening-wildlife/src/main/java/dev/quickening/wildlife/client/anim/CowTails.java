package dev.quickening.wildlife.client.anim;

import dev.quickening.wildlife.QuickeningWildlifeMod;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Las colas de un fotograma, juntas: al acabar de dibujarlo se calculan en otro hilo para el siguiente. */
public final class CowTails {
    private CowTails() {}

    private static final ExecutorService THREAD = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Quickening Wildlife: colas");
        thread.setDaemon(true);
        return thread;
    });
    private static Batch open = new Batch();

    static final class Batch {
        private final List<CowTail> tails = new ArrayList<>();
        private CompletableFuture<Void> done;

        boolean started() {
            return done != null;
        }

        void join() {
            done.join();
        }

        private void run() {
            for (CowTail tail : tails) {
                try {
                    tail.run();
                } catch (RuntimeException e) {
                    QuickeningWildlifeMod.LOGGER.error("No se pudo calcular la cola de una vaca", e);
                }
            }
        }
    }

    static Batch add(CowTail tail) {
        open.tails.add(tail);
        return open;
    }

    /** Al acabar cada fotograma. */
    public static void flush() {
        if (open.tails.isEmpty()) return;
        Batch batch = open;
        open = new Batch();
        batch.done = CompletableFuture.runAsync(batch::run, THREAD);
    }
}
