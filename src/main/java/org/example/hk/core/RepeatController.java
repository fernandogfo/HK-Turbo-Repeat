package org.example.hk.core;

import org.example.hk.config.Config;
import org.example.hk.input.InputSink;
import org.example.hk.util.Log;
import org.example.hk.win32.KeyCodes;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/** Controla um repetidor por tecla, com geração para cancelamento seguro. */
public final class RepeatController {
    private final Config config;
    private final InputSink sink;
    private final ScheduledExecutorService scheduler;
    private final Map<Integer, RepeatTask> active = new ConcurrentHashMap<>();
    private final AtomicLong generation = new AtomicLong();
    private final AtomicLong cycles = new AtomicLong();
    private final Random random = new Random();

    public RepeatController(Config config, InputSink sink) {
        this.config = config;
        this.sink = sink;
        this.scheduler = Executors.newScheduledThreadPool(
                Math.max(1, config.maxConcurrentKeys()),
                runnable -> {
                    Thread thread = new Thread(runnable, "hk-repeat");
                    thread.setDaemon(true);
                    return thread;
                }
        );
    }

    public void start(int vk, int scanCode, boolean extended) {
        start(vk, scanCode, extended, 0);
    }

    public void start(int vk, int scanCode, boolean extended, long delayMs) {
        long id = generation.incrementAndGet();
        RepeatTask task = new RepeatTask(vk, scanCode, extended, id);
        if (active.putIfAbsent(vk, task) != null) {
            return;
        }
        task.schedule(delayMs);
        if (delayMs > 0) {
            Log.info("Turbo iniciado com atraso de " + delayMs + " ms: " + KeyCodes.name(vk));
        } else {
            Log.always("Turbo iniciado: " + KeyCodes.name(vk));
        }
    }

    public void stop(int vk) {
        RepeatTask task = active.remove(vk);
        if (task == null) {
            return;
        }
        task.cancel();
        Log.always("Turbo parado: " + KeyCodes.name(vk));
    }

    public void stopAll() {
        for (Integer vk : List.copyOf(active.keySet())) {
            stop(vk);
        }
    }

    public void shutdown() {
        stopAll();
        scheduler.shutdownNow();
        sink.close();
    }

    private int nextDelayMs() {
        int jitter = config.jitterMs();
        if (jitter == 0) {
            return config.intervalMs();
        }
        int variation = random.nextInt(jitter * 2 + 1) - jitter;
        return Math.max(1, config.intervalMs() + variation);
    }

    private final class RepeatTask implements Runnable {
        private final int vk;
        private final int scanCode;
        private final boolean extended;
        private final long id;
        private volatile boolean cancelled;
        private ScheduledFuture<?> future;

        private RepeatTask(int vk, int scanCode, boolean extended, long id) {
            this.vk = vk;
            this.scanCode = scanCode;
            this.extended = extended;
            this.id = id;
        }

        private void schedule(long delayMs) {
            if (cancelled) {
                return;
            }
            future = scheduler.schedule(this, Math.max(0, delayMs), TimeUnit.MILLISECONDS);
        }

        private void cancel() {
            cancelled = true;
            if (future != null) {
                future.cancel(false);
            }
        }

        @Override
        public void run() {
            RepeatTask current = active.get(vk);
            if (cancelled || current != this || current.id != id) {
                return;
            }
            try {
                sink.sendDown(scanCode, extended);
                try {
                    Thread.sleep(Math.max(1, config.holdMs()));
                } finally {
                    // Mesmo se a tarefa for cancelada durante a espera, soltamos a tecla.
                    sink.sendUp(scanCode, extended);
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                cancelled = true;
                return;
            } catch (RuntimeException exception) {
                Log.error("Falha ao repetir " + KeyCodes.name(vk), exception);
                cancelled = true;
                active.remove(vk, this);
                return;
            }
            if (cycles.incrementAndGet() % 200 == 0) {
                Log.always("Ciclos enviados: " + cycles.get());
            }
            schedule(nextDelayMs());
        }
    }
}
