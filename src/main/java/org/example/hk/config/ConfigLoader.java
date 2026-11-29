package org.example.hk.config;

import org.example.hk.util.Log;
import org.example.hk.win32.KeyCodes;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;

/** Carrega, valida e salva configurações. */
public final class ConfigLoader {
    public static final Path DEFAULT_PATH = resolveDefaultPath();
    public static final String DEFAULT_TOGGLE = "F8";
    public static final String DEFAULT_EXCLUDED = "F8,CTRL,SHIFT,ALT,WIN,TAB,W,A,S,D,SPACE";
    public static final String DEFAULT_COMBO = "D";
    public static final String DEFAULT_REPEAT = "1,2,3,4,5,6,Q,E,R,T,F,C,V,G,H,NUM 7,NUM 8,NUM 5,NUM 4,D";
    public static final int DEFAULT_INTERVAL_MS = 5;
    public static final int DEFAULT_HOLD_MS = 2;
    public static final int DEFAULT_JITTER_MS = 1;
    public static final int DEFAULT_MAX_CONCURRENT = 4;

    private ConfigLoader() {
    }

    public static Config defaults() {
        Properties properties = new Properties();
        return parse(properties, false);
    }

    public static Config load() {
        return load(DEFAULT_PATH);
    }

    public static Config load(Path path) {
        Properties properties = new Properties();
        boolean loaded = loadFile(path, properties);
        if (!loaded && path.equals(DEFAULT_PATH)) {
            // Compatibilidade com instalação/local antigo.
            loaded = loadFile(Path.of("config", "hk.properties"), properties);
            if (loaded) {
                Log.info("Configuração legada carregada de config/hk.properties.");
            }
        }
        if (!loaded) {
            loaded = loadClasspath(properties);
        }
        if (!loaded) {
            Log.warn("Arquivo " + path + " não encontrado. Usando valores padrão.");
        }
        return parse(properties, true);
    }

    public static Config parse(Properties properties, boolean logWarnings) {
        List<String> warnings = new ArrayList<>();

        int toggleVk = parseToggle(properties, warnings);
        Set<Integer> excluded = parseKeyList(properties, "excluded.keys", DEFAULT_EXCLUDED, warnings);
        excluded.add(toggleVk);
        Set<Integer> combo = parseKeyList(properties, "modifier.combo.keys", DEFAULT_COMBO, warnings);
        Set<Integer> repeat = parseKeyList(properties, "repeat.keys", DEFAULT_REPEAT, warnings);

        int interval = intProperty(properties, "interval.ms", DEFAULT_INTERVAL_MS, 1, 1000, warnings);
        int jitter = intProperty(properties, "jitter.ms", DEFAULT_JITTER_MS, 0, Math.max(0, interval - 1), warnings);
        int hold = intProperty(properties, "hold.ms", DEFAULT_HOLD_MS, 1, Math.max(1, interval - jitter - 1), warnings);
        int maxConcurrent = intProperty(properties, "max.concurrent.keys", DEFAULT_MAX_CONCURRENT, 1, 32, warnings);
        boolean log = boolProperty(properties, "log.enabled", false);
        boolean sound = boolProperty(properties, "sound.enabled", true);

        if (interval - jitter <= hold) {
            int adjusted = Math.max(1, interval - jitter - 1);
            warnings.add("hold.ms ajustado de " + hold + " para " + adjusted + " ms para caber no intervalo.");
            hold = adjusted;
        }

        if (logWarnings) {
            for (String warning : warnings) {
                Log.warn(warning);
            }
        }

        return new Config(toggleVk, Set.copyOf(excluded), Set.copyOf(combo), Set.copyOf(repeat), interval, hold, jitter, log, sound, maxConcurrent);
    }

    public static void save(Path path, Config config) throws IOException {
        Path parent = path.toAbsolutePath().normalize().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Properties properties = toProperties(config);
        try (OutputStream output = Files.newOutputStream(path)) {
            properties.store(output, "HK Turbo-Repeat configuration");
        }
    }

    public static Properties toProperties(Config config) {
        Properties properties = new Properties();
        properties.setProperty("toggle.key", KeyCodes.name(config.toggleVk()));
        properties.setProperty("excluded.keys", formatKeySet(config.excludedVks()));
        properties.setProperty("modifier.combo.keys", formatKeySet(config.modifierComboVks()));
        properties.setProperty("repeat.keys", formatKeySet(config.repeatVks()));
        properties.setProperty("interval.ms", Integer.toString(config.intervalMs()));
        properties.setProperty("hold.ms", Integer.toString(config.holdMs()));
        properties.setProperty("jitter.ms", Integer.toString(config.jitterMs()));
        properties.setProperty("log.enabled", Boolean.toString(config.logEnabled()));
        properties.setProperty("sound.enabled", Boolean.toString(config.soundEnabled()));
        properties.setProperty("max.concurrent.keys", Integer.toString(config.maxConcurrentKeys()));
        return properties;
    }

    public static String formatKeySet(Set<Integer> vks) {
        return vks.stream()
                .map(KeyCodes::normalize)
                .distinct()
                .sorted(Comparator.comparingInt(ConfigLoader::keyOrder).thenComparing(KeyCodes::name))
                .map(KeyCodes::name)
                .collect(Collectors.joining(","));
    }

    public static Set<Integer> parseKeyNames(String raw, List<String> warnings) {
        Set<Integer> result = new LinkedHashSet<>();
        if (raw == null) {
            return result;
        }
        for (String part : raw.split(",")) {
            String name = part.trim().toUpperCase(Locale.ROOT);
            if (name.isEmpty()) {
                continue;
            }
            OptionalInt vk = KeyCodes.vk(name);
            if (vk.isPresent()) {
                result.add(KeyCodes.normalize(vk.getAsInt()));
            } else if (warnings != null) {
                warnings.add("Tecla desconhecida: " + name);
            }
        }
        return result;
    }

    public static String normalizeKeyName(String name) {
        OptionalInt vk = KeyCodes.vk(name);
        return vk.isPresent() ? KeyCodes.name(vk.getAsInt()) : null;
    }

    public static Path resolveDefaultPath() {
        String override = System.getProperty("hk.config.path");
        if (override != null && !override.isBlank()) {
            return Path.of(override.trim()).toAbsolutePath().normalize();
        }

        Path local = Path.of("config", "hk.properties").toAbsolutePath().normalize();
        if (Files.isRegularFile(local)) {
            return local;
        }

        try {
            Path docs = Path.of(System.getProperty("user.home"), "Documents");
            if (!Files.isDirectory(docs)) {
                Path oneDrive = Path.of(System.getProperty("user.home"), "OneDrive", "Documents");
                if (Files.isDirectory(oneDrive)) {
                    docs = oneDrive;
                }
            }
            Path dir = docs.resolve("HK-Turbo-Repeat");
            Files.createDirectories(dir);
            return dir.resolve("hk.properties").toAbsolutePath().normalize();
        } catch (Exception exception) {
            return local;
        }
    }

    private static int keyOrder(int vk) {
        if (vk >= KeyCodes.VK_0 && vk <= KeyCodes.VK_0 + 9) return vk;
        if (vk >= KeyCodes.VK_A && vk <= KeyCodes.VK_A + 25) return 100 + vk;
        if (vk >= KeyCodes.VK_F1 && vk <= KeyCodes.VK_F12) return 200 + vk;
        if (vk >= KeyCodes.VK_NUMPAD0 && vk <= KeyCodes.VK_NUMPAD9) return 300 + vk;
        return 400 + vk;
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

    private static int parseToggle(Properties properties, List<String> warnings) {
        String value = properties.getProperty("toggle.key", DEFAULT_TOGGLE).trim().toUpperCase(Locale.ROOT);
        OptionalInt vk = KeyCodes.vk(value);
        if (vk.isEmpty()) {
            warnings.add("toggle.key inválido: " + value + ". Usando " + DEFAULT_TOGGLE + ".");
            return KeyCodes.VK_F1 + 7;
        }
        return KeyCodes.normalize(vk.getAsInt());
    }

    private static Set<Integer> parseKeyList(Properties properties, String key, String fallback, List<String> warnings) {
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
                warnings.add("Tecla desconhecida em " + key + ": " + name);
            }
        }
        return result;
    }

    private static int intProperty(Properties properties, String key, int fallback, int min, int max, List<String> warnings) {
        String raw = properties.getProperty(key);
        if (raw == null) {
            return fallback;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < min || value > max) {
                warnings.add(key + "=" + value + " fora da faixa " + min + "-" + max + ". Usando " + fallback + ".");
                return fallback;
            }
            return value;
        } catch (NumberFormatException exception) {
            warnings.add(key + " inválido: " + raw + ". Usando " + fallback + ".");
            return fallback;
        }
    }

    private static boolean boolProperty(Properties properties, String key, boolean fallback) {
        String raw = properties.getProperty(key);
        return raw == null ? fallback : Boolean.parseBoolean(raw.trim());
    }
}
