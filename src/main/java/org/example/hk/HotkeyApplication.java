package org.example.hk;

import org.example.hk.audio.SoundFeedback;
import org.example.hk.config.Config;
import org.example.hk.config.ConfigLoader;
import org.example.hk.core.KeyStateTracker;
import org.example.hk.core.RepeatController;
import org.example.hk.input.InputSink;
import org.example.hk.input.SendInputSink;
import org.example.hk.model.KeyEvent;
import org.example.hk.util.Log;
import org.example.hk.win32.KeyCodes;
import org.example.hk.win32.NativeTimer;
import org.example.hk.win32.Win32KeyboardHook;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/** Núcleo de inicialização do HK Turbo-Repeat, chamado por org.example.Main. */
public final class HotkeyApplication {
    private static final AtomicBoolean running = new AtomicBoolean(true);
    private static final AtomicBoolean shutdownDone = new AtomicBoolean(false);

    public static void run() {
        Config config = ConfigLoader.load();
        Log.setEnabled(config.logEnabled());
        Log.info("HK Turbo-Repeat iniciado.");
        Log.info("Pressione " + KeyCodes.name(config.toggleVk()) + " para ligar/desligar o turbo.");
        String blacklist = config.excludedVks().stream()
                .map(KeyCodes::name)
                .sorted()
                .collect(Collectors.joining(","));
        Log.always("Blacklist: " + blacklist);
        String combos = config.modifierComboVks().stream()
                .map(KeyCodes::name)
                .sorted()
                .collect(Collectors.joining(","));
        Log.always("Combos com modificador: " + (combos.isEmpty() ? "nenhum" : combos));
        String repeatKeys = config.repeatVks().isEmpty()
                ? "todas as nao excluidas"
                : config.repeatVks().stream()
                        .map(KeyCodes::name)
                        .sorted()
                        .collect(Collectors.joining(","));
        Log.always("Repeat.keys: " + repeatKeys);
        Log.always("Timing: intervalo=" + config.intervalMs()
                + " ms, hold=" + config.holdMs()
                + " ms, jitter=" + config.jitterMs() + " ms");

        NativeTimer.begin(1);

        InputSink sink = new SendInputSink();
        RepeatController repeats = new RepeatController(config, sink);
        SoundFeedback sound = new SoundFeedback();
        KeyStateTracker tracker = new KeyStateTracker(config, repeats, sound);
        Win32KeyboardHook hook = new Win32KeyboardHook();
        hook.start();

        Runtime.getRuntime().addShutdownHook(new Thread(
                () -> shutdown(hook, repeats, sound),
                "hk-shutdown"
        ));

        Thread dispatcher = new Thread(() -> dispatch(hook, tracker), "hk-dispatcher");
        dispatcher.setDaemon(true);
        dispatcher.start();

        Log.info("Pronto. Ctrl+C para encerrar.");
        while (running.get()) {
            try {
                Thread.sleep(250);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                running.set(false);
            }
        }
        shutdown(hook, repeats, sound);
    }

    private static void dispatch(Win32KeyboardHook hook, KeyStateTracker tracker) {
        while (running.get()) {
            try {
                KeyEvent event = hook.takeEvent();
                if (event != null) {
                    tracker.onEvent(event);
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private static void shutdown(Win32KeyboardHook hook, RepeatController repeats, SoundFeedback sound) {
        if (!shutdownDone.compareAndSet(false, true)) {
            return;
        }
        running.set(false);
        Log.info("Encerrando HK Turbo-Repeat...");
        repeats.shutdown();
        sound.close();
        hook.stop();
        NativeTimer.end(1);
        Log.info("HK encerrado.");
    }
}
