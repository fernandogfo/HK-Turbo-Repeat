package org.example.hk.core;

import org.example.hk.audio.SoundFeedback;
import org.example.hk.config.Config;
import org.example.hk.model.KeyEvent;
import org.example.hk.util.Log;
import org.example.hk.win32.KeyCodes;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Aplica as regras de estado, blacklist, combos e toggle aos eventos capturados. */
public final class KeyStateTracker {
    private static final long MODIFIER_RELEASE_COOLDOWN_MS = 50;
    private static final Set<Integer> MODIFIERS = Set.of(
            KeyCodes.VK_CONTROL, KeyCodes.VK_SHIFT, KeyCodes.VK_MENU, KeyCodes.VK_LWIN
    );

    private final AtomicReference<Config> config;
    private final RepeatController repeats;
    private final SoundFeedback sound;
    private final Set<Integer> held = ConcurrentHashMap.newKeySet();
    private final Map<Integer, KeyEvent> heldEvents = new ConcurrentHashMap<>();
    private final Set<Integer> comboRepeats = ConcurrentHashMap.newKeySet();
    private volatile boolean armed = false;
    private volatile boolean captureMode = false;
    private boolean toggleHeld = false;
    private long lastModifierReleaseNanos = Long.MIN_VALUE;
    private long injectedDiscarded = 0;

    public KeyStateTracker(Config config, RepeatController repeats, SoundFeedback sound) {
        this.config = new AtomicReference<>(config);
        this.repeats = repeats;
        this.sound = sound;
    }

    public synchronized void onEvent(KeyEvent event) {
        Config current = config.get();
        if (event.injected()) {
            // O SendInput dispara o mesmo hook; descartamos para não criar um loop.
            if (++injectedDiscarded % 1000 == 0) {
                Log.always("Eventos injetados descartados: " + injectedDiscarded);
            }
            return;
        }

        int vk = KeyCodes.normalize(event.vk());
        if (captureMode) {
            return;
        }

        if (vk == current.toggleVk()) {
            // Alterna apenas na transição de pressionado; o key up não deve desligar de novo.
            if (event.pressed()) {
                if (toggleHeld) {
                    return; // repetição automática do Windows enquanto toggle está segurada
                }
                toggleHeld = true;
                setArmedInternal(!armed, current);
            } else {
                toggleHeld = false;
            }
            return;
        }

        if (!armed) {
            return;
        }

        if (current.excludedVks().contains(vk)) {
            onExcludedKey(vk, event, current);
            return;
        }

        if (event.pressed()) {
            if (!isRepeatable(vk, current)) {
                return;
            }
            if (!held.add(vk)) {
                // Repetição automática do Windows: um repetidor por tecla já basta.
                return;
            }
            startRepeat(vk, event);
        } else if (held.remove(vk)) {
            repeats.stop(vk);
        }
    }

    private void onExcludedKey(int vk, KeyEvent event, Config current) {
        if (event.pressed()) {
            held.add(vk);
            heldEvents.put(vk, event);

            if (MODIFIERS.contains(vk)) {
                // Combos podem começar em qualquer ordem: CTRL antes de D ou D antes de CTRL.
                for (Integer comboVk : current.modifierComboVks()) {
                    KeyEvent stored = heldEvents.get(comboVk);
                    if (stored != null && isRepeatable(comboVk, current) && comboRepeats.add(comboVk)) {
                        startRepeat(comboVk, stored);
                    }
                }
            } else if (current.modifierComboVks().contains(vk)
                    && isRepeatable(vk, current)
                    && hasModifierHeld()
                    && comboRepeats.add(vk)) {
                startRepeat(vk, event);
            }
            return;
        }

        held.remove(vk);
        heldEvents.remove(vk);
        if (comboRepeats.remove(vk)) {
            repeats.stop(vk);
        }
        if (MODIFIERS.contains(vk)) {
            // Evita que o jogo ainda esteja com o modificador pendente na próxima tecla.
            lastModifierReleaseNanos = System.nanoTime();
            stopAllComboRepeats();
        }
    }

    private boolean isRepeatable(int vk, Config current) {
        // Lista vazia preserva o comportamento original: qualquer tecla não excluída.
        return current.repeatVks().isEmpty() || current.repeatVks().contains(vk);
    }

    private boolean hasModifierHeld() {
        for (Integer vk : held) {
            if (MODIFIERS.contains(vk)) {
                return true;
            }
        }
        return false;
    }

    private void startRepeat(int vk, KeyEvent event) {
        long elapsed = System.nanoTime() - lastModifierReleaseNanos;
        long delayMs = Math.max(0, MODIFIER_RELEASE_COOLDOWN_MS - TimeUnit.NANOSECONDS.toMillis(elapsed));
        repeats.start(vk, event.scanCode(), event.extended(), delayMs);
    }

    private void stopAllComboRepeats() {
        for (Integer vk : List.copyOf(comboRepeats)) {
            if (comboRepeats.remove(vk)) {
                repeats.stop(vk);
            }
        }
    }

    public synchronized void updateConfig(Config newConfig) {
        config.set(newConfig);
        if (!armed) {
            return;
        }
        for (Integer vk : List.copyOf(held)) {
            if (MODIFIERS.contains(vk)) {
                continue;
            }
            boolean excluded = newConfig.excludedVks().contains(vk);
            boolean combo = excluded && newConfig.modifierComboVks().contains(vk) && hasModifierHeld();
            boolean repeatable = !excluded && isRepeatable(vk, newConfig);
            if ((repeatable || combo) && isRepeatable(vk, newConfig)) {
                if (!comboRepeats.contains(vk) && !activeRepeatCandidate(vk, newConfig)) {
                    KeyEvent stored = heldEvents.get(vk);
                    if (stored != null) {
                        if (combo) {
                            comboRepeats.add(vk);
                        }
                        startRepeat(vk, stored);
                    }
                }
                continue;
            }
            comboRepeats.remove(vk);
            repeats.stop(vk);
        }
    }

    private boolean activeRepeatCandidate(int vk, Config current) {
        return held.contains(vk) && (!current.excludedVks().contains(vk) || comboRepeats.contains(vk));
    }

    public synchronized void setArmed(boolean newArmed) {
        setArmedInternal(newArmed, config.get());
    }

    private void setArmedInternal(boolean newArmed, Config current) {
        if (armed == newArmed) {
            return;
        }
        armed = newArmed;
        if (!armed) {
            held.clear();
            heldEvents.clear();
            comboRepeats.clear();
            repeats.stopAll();
        }
        Log.always("Turbo " + (armed ? "ARMED" : "DISARMED") + " (" + KeyCodes.name(current.toggleVk()) + ")");
        if (current.soundEnabled()) {
            if (armed) {
                sound.activated();
            } else {
                sound.deactivated();
            }
        }
    }

    public void setCaptureMode(boolean captureMode) {
        this.captureMode = captureMode;
    }

    public boolean isCaptureMode() {
        return captureMode;
    }

    public Config currentConfig() {
        return config.get();
    }

    public boolean isArmed() {
        return armed;
    }
}
