package org.example.hk.config;

import org.example.hk.util.Log;
import org.example.hk.win32.KeyCodes;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.Properties;
import java.util.Set;

/** Carrega config/hk.properties, com fallback para valores padrão. */
public final class ConfigLoader {
    public static final Path DEFAULT_PATH = Path.of("config", "hk.properties");

    private ConfigLoader() {
    }

    public static Config load() {
        return load(DEFAULT_PATH);
    }

    public static Config load(Path path) {
        Properties properties = new Properties();
        boolean loaded = loadFile(path, properties) || loadClasspath(properties);
        if (!loaded) {
            Log.warn("Arquivo " + path + " não encontrado. Usando valores padrão.");
        } else {
            Log.info("Configuração carregada de " + path + ".");
        }

        int toggleVk = parseToggle(properties);
        Set<Integer> excluded = parseExcluded(properties, toggleVk);
        Set<Integer> combo = parseComboKeys(properties);
        Set<Integer> repeat = parseKeyList(properties, "repeat.keys", "");
        int interval = intProperty(properties, "interval.ms", 5, 1, 1000);
        int jitter = intProperty(properties, "jitter.ms", 1, 0, Math.max(0, interval - 1));
        int hold = intProperty(properties, "hold.ms", 2, 1, Math.max(1, interval - jitter - 1));
        int maxConcurrent = intProperty(properties, "max.concurrent.keys", 4, 1, 32);
        boolean log = boolProperty(properties, "log.enabled", false);
        boolean sound = boolProperty(properties, "sound.enabled", true);

        if (interval - jitter <= hold && jitter > 0) {
            int adjusted = Math.max(1, interval - jitter - 1);
            Log.warn("hold.ms ajustado de " + hold + " para " + adjusted + " ms para caber no intervalo.");
            hold = adjusted;
        }

        return new Config(toggleVk, excluded, combo, repeat, interval, hold, jitter, log, sound, maxConcurrent);
    }

    private static boolean loadFile(Path path, Properties properties) {
        if (!Files.isRegularFile(path)) {
            return false;
        }
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
            return true;
        } catch (IOException exception) {
            Log.warn("Não foi possível ler " + path + ": " + exception.getMessage());
            return false;
        }
    }

    private static boolean loadClasspath(Properties properties) {
        try (InputStream input = ConfigLoader.class.getResourceAsStream("/config/hk.properties")) {
            if (input == null) {
                return false;
            }
            properties.load(input);
            return true;
        } catch (IOException exception) {
            Log.warn("Não foi possível ler config/hk.properties do classpath: " + exception.getMessage());
            return false;
        }
    }

    private static int parseToggle(Properties properties) {
        String value = properties.getProperty("toggle.key", "F8").trim().toUpperCase(Locale.ROOT);
        OptionalInt vk = KeyCodes.vk(value);
        if (vk.isEmpty()) {
            Log.warn("toggle.key inválido: " + value + ". Usando F8.");
            return KeyCodes.VK_F1 + 7;
        }
        return vk.getAsInt();
    }

    private static Set<Integer> parseExcluded(Properties properties, int toggleVk) {
        Set<Integer> result = new HashSet<>();
        String raw = properties.getProperty("excluded.keys", "F8,CTRL,SHIFT,ALT,WIN,TAB,W,A,S,D,SPACE");
        for (String part : raw.split(",")) {
            String name = part.trim().toUpperCase(Locale.ROOT);
            if (name.isEmpty()) {
                continue;
            }
            OptionalInt vk = KeyCodes.vk(name);
            if (vk.isPresent()) {
                result.add(KeyCodes.normalize(vk.getAsInt()));
            } else {
                Log.warn("Tecla desconhecida na blacklist: " + name);
            }
        }
        result.add(toggleVk);
        return result;
    }

    private static Set<Integer> parseComboKeys(Properties properties) {
        return parseKeyList(properties, "modifier.combo.keys", "D");
    }

    private static Set<Integer> parseKeyList(Properties properties, String key, String fallback) {
        Set<Integer> result = new HashSet<>();
        String raw = properties.getProperty(key, fallback);
        for (String part : raw.split(",")) {
            String name = part.trim().toUpperCase(Locale.ROOT);
            if (name.isEmpty()) {
                continue;
            }
            OptionalInt vk = KeyCodes.vk(name);
            if (vk.isPresent()) {
                result.add(KeyCodes.normalize(vk.getAsInt()));
            } else {
                Log.warn("Tecla desconhecida em " + key + ": " + name);
            }
        }
        return result;
    }

    private static int intProperty(Properties properties, String key, int fallback, int min, int max) {
        String raw = properties.getProperty(key);
        if (raw == null) {
            return fallback;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < min || value > max) {
                Log.warn(key + "=" + value + " fora da faixa " + min + "-" + max + ". Usando " + fallback + ".");
                return fallback;
            }
            return value;
        } catch (NumberFormatException exception) {
            Log.warn(key + " inválido: " + raw + ". Usando " + fallback + ".");
            return fallback;
        }
    }

    private static boolean boolProperty(Properties properties, String key, boolean fallback) {
        String raw = properties.getProperty(key);
        return raw == null ? fallback : Boolean.parseBoolean(raw.trim());
    }
}
