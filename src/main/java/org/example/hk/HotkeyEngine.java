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

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/** Engine controlável do HK, usado pela GUI e pelo modo headless. */
public final class HotkeyEngine {
    public interface Listener {
        default void onStateChanged(boolean armed, Config config) {
        }

        default void onConfigChanged(Config config) {
        }

        default void onError(String message, Throwable throwable) {
        }
    }

    private final Path configPath;
    private final AtomicReference<Config> config;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean shutdownDone = new AtomicBoolean(false);
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();

    private InputSink sink;
    private RepeatController repeats;
    private SoundFeedback sound;
    private KeyStateTracker tracker;
    private Win32KeyboardHook hook;
    private Thread dispatcher;

    public HotkeyEngine(Path configPath, Config initialConfig) {
        this.configPath = configPath == null ? ConfigLoader.DEFAULT_PATH : configPath;
        this.config = new AtomicReference<>(initialConfig == null ? ConfigLoader.defaults() : initialConfig);
    }

    public static HotkeyEngine create(Path configPath) {
        Config loaded = ConfigLoader.load(configPath == null ? ConfigLoader.DEFAULT_PATH : configPath);
        return new HotkeyEngine(configPath, loaded);
    }

    public synchronized void start() {
        if (running.get()) {
            return;
        }
        shutdownDone.set(false);
        Config current = config.get();
        Log.setEnabled(current.logEnabled());
        Log.info("HK Turbo-Repeat iniciado.");
        Log.info("Pressione " + KeyCodes.name(current.toggleVk()) + " para ligar/desligar o turbo.");

        NativeTimer.begin(1);
        sink = new SendInputSink();
        repeats = new RepeatController(current, sink);
        sound = new SoundFeedback();
        tracker = new KeyStateTracker(current, repeats, sound);
        hook = new Win32KeyboardHook();
        hook.start();

        running.set(true);
        dispatcher = new Thread(this::dispatchLoop, "hk-dispatcher");
        dispatcher.setDaemon(true);
        dispatcher.start();

        notifyState();
        notifyConfig();
    }

    private void dispatchLoop() {
        while (running.get()) {
            try {
                KeyEvent event = hook.takeEvent();
                if (event == null) {
                    continue;
                }
                boolean before = tracker.isArmed();
                tracker.onEvent(event);
                boolean after = tracker.isArmed();
                if (before != after) {
                    notifyState();
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            } catch (RuntimeException exception) {
                Log.error("Erro no dispatcher do HK", exception);
                notifyError("Erro no dispatcher do HK", exception);
            }
        }
    }

    public synchronized void applyConfig(Config newConfig) {
        Config previous = config.getAndSet(newConfig);
        Log.setEnabled(newConfig.logEnabled());
        if (repeats != null) {
            repeats.updateConfig(newConfig);
        }
        if (tracker != null) {
            tracker.updateConfig(newConfig);
            if (previous == null || previous.toggleVk() != newConfig.toggleVk()) {
                Log.always("Tecla de toggle atual: " + KeyCodes.name(newConfig.toggleVk()));
            }
        }
        notifyConfig();
        notifyState();
    }

    public void saveConfig() throws IOException {
        saveConfig(configPath);
    }

    public synchronized void saveConfig(Path path) throws IOException {
        ConfigLoader.save(path, config.get());
        Log.always("Configuração salva em " + path.toAbsolutePath().normalize());
    }

    public synchronized Config reloadConfig() {
        Config loaded = ConfigLoader.load(configPath);
        applyConfig(loaded);
        return loaded;
    }

    public void addListener(Listener listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    public Config getConfig() {
        return config.get();
    }

    public Path getConfigPath() {
        return configPath;
    }

    public boolean isRunning() {
        return running.get();
    }

    public boolean isArmed() {
        return tracker != null && tracker.isArmed();
    }

    public void setArmed(boolean armed) {
        if (tracker != null) {
            tracker.setArmed(armed);
            notifyState();
        }
    }

    public void toggleArmed() {
        setArmed(!isArmed());
    }

    public void setCaptureMode(boolean captureMode) {
        if (tracker != null) {
            tracker.setCaptureMode(captureMode);
        }
    }

    public boolean isCaptureMode() {
        return tracker != null && tracker.isCaptureMode();
    }

    public synchronized void shutdown() {
        if (!shutdownDone.compareAndSet(false, true)) {
            return;
        }
        running.set(false);
        Log.info("Encerrando HK Turbo-Repeat...");
        if (repeats != null) {
            repeats.shutdown();
            repeats = null;
        }
        if (sound != null) {
            sound.close();
            sound = null;
        }
        if (hook != null) {
            hook.stop();
            hook = null;
        }
        if (dispatcher != null) {
            dispatcher.interrupt();
            dispatcher = null;
        }
        tracker = null;
        sink = null;
        NativeTimer.end(1);
        Log.info("HK encerrado.");
    }

    private void notifyState() {
        Config current = config.get();
        boolean armed = isArmed();
        forEachListener(listener -> listener.onStateChanged(armed, current));
    }

    private void notifyConfig() {
        Config current = config.get();
        forEachListener(listener -> listener.onConfigChanged(current));
    }

    private void notifyError(String message, Throwable throwable) {
        forEachListener(listener -> listener.onError(message, throwable));
    }

    private void forEachListener(Consumer<Listener> action) {
        for (Listener listener : listeners) {
            try {
                action.accept(listener);
            } catch (RuntimeException exception) {
                Log.error("Falha ao notificar listener da UI", exception);
            }
        }
    }
}
