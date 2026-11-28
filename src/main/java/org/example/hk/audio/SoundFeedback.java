package org.example.hk.audio;

import org.example.hk.util.Log;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Tons curtos gerados em memória para sinalizar ativação e desativação. */
public final class SoundFeedback {
    private static final float SAMPLE_RATE = 44_100f;
    private static final int ACTIVATE_FREQ = 880;
    private static final int DEACTIVATE_FREQ = 440;
    private static final int DURATION_MS = 90;

    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "hk-sound");
        thread.setDaemon(true);
        return thread;
    });

    public void activated() {
        play(ACTIVATE_FREQ);
    }

    public void deactivated() {
        play(DEACTIVATE_FREQ);
    }

    private void play(int frequencyHz) {
        executor.submit(() -> tone(frequencyHz, DURATION_MS));
    }

    private void tone(int frequencyHz, int durationMs) {
        AudioFormat format = new AudioFormat(SAMPLE_RATE, 8, 1, true, true);
        try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
            line.open(format, 4096);
            line.start();
            int samples = (int) (SAMPLE_RATE * durationMs / 1000);
            byte[] buffer = new byte[samples];
            for (int i = 0; i < samples; i++) {
                double time = i / SAMPLE_RATE;
                // Envelope simples para evitar estalo no início e no fim.
                double envelope = Math.min(1.0, Math.min(i, samples - 1 - i) / (SAMPLE_RATE * 0.005));
                buffer[i] = (byte) (Math.sin(2 * Math.PI * frequencyHz * time) * 80 * envelope);
            }
            line.write(buffer, 0, buffer.length);
            line.drain();
            line.stop();
        } catch (LineUnavailableException exception) {
            Log.warn("Não foi possível reproduzir o som de feedback: " + exception.getMessage());
        }
    }

    public void close() {
        executor.shutdownNow();
    }
}
