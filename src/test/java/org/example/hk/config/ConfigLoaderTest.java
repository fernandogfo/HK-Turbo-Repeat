package org.example.hk.config;

import org.example.hk.win32.KeyCodes;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class ConfigLoaderTest {

    @TempDir
    Path tempDir;

    @Test
    void defaultsUseExpectedJitter() {
        Config config = ConfigLoader.defaults();
        assertEquals(1, config.jitterMs());
        assertEquals(5, config.intervalMs());
        assertEquals(2, config.holdMs());
        assertTrue(config.excludedVks().contains(config.toggleVk()));
    }

    @Test
    void saveAndLoadPreservesJitterWhenUiDoesNotExposeIt() throws Exception {
        Config original = new Config(
                KeyCodes.vk("F9").orElseThrow(),
                java.util.Set.of(KeyCodes.vk("F9").orElseThrow(), KeyCodes.vk("CTRL").orElseThrow()),
                java.util.Set.of(KeyCodes.vk("D").orElseThrow()),
                java.util.Set.of(KeyCodes.vk("R").orElseThrow()),
                20, 3, 1, true, false, 6
        );
        Path file = tempDir.resolve("hk.properties");
        ConfigLoader.save(file, original);
        Config loaded = ConfigLoader.load(file);

        assertEquals(original.toggleVk(), loaded.toggleVk());
        assertEquals(original.intervalMs(), loaded.intervalMs());
        assertEquals(original.holdMs(), loaded.holdMs());
        assertEquals(1, loaded.jitterMs());
        assertEquals(original.maxConcurrentKeys(), loaded.maxConcurrentKeys());
        assertEquals(original.logEnabled(), loaded.logEnabled());
        assertEquals(original.soundEnabled(), loaded.soundEnabled());
        assertTrue(loaded.excludedVks().contains(loaded.toggleVk()));
    }

    @Test
    void parseAdjustsInvalidHold() {
        Properties p = new Properties();
        p.setProperty("interval.ms", "5");
        p.setProperty("jitter.ms", "1");
        p.setProperty("hold.ms", "10");
        Config config = ConfigLoader.parse(p, false);
        assertTrue(config.holdMs() < config.intervalMs() - config.jitterMs());
    }

    @Test
    void parseUnknownKeysDoesNotThrow() {
        Properties p = new Properties();
        p.setProperty("excluded.keys", "CTRL,NOPE,F8");
        p.setProperty("repeat.keys", "R,WHAT");
        Config config = ConfigLoader.parse(p, false);
        assertTrue(config.excludedVks().contains(KeyCodes.VK_CONTROL));
        assertTrue(config.repeatVks().contains(KeyCodes.VK_A + ('R' - 'A')));
    }
}
