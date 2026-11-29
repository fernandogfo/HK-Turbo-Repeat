package org.example.hk;

import org.example.hk.config.ConfigLoader;
import org.example.hk.util.Log;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

/** Modo headless/console, compatível com a execução anterior. */
public final class HotkeyApplication {
    private static final AtomicBoolean running = new AtomicBoolean(true);

    private HotkeyApplication() {
    }

    public static void run() {
        run(ConfigLoader.DEFAULT_PATH);
    }

    public static void run(Path configPath) {
        HotkeyEngine engine = HotkeyEngine.create(configPath);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            running.set(false);
            engine.shutdown();
        }, "hk-shutdown"));

        engine.start();
        Log.info("Pronto. Ctrl+C para encerrar.");
        while (running.get()) {
            try {
                Thread.sleep(250);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                running.set(false);
            }
        }
        engine.shutdown();
    }
}
