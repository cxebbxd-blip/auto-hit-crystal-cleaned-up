package dev.cxebby.autohitcrystal;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;

final class AutoHitCrystalSettings {
    enum Setting {
        HIT("autoHitCrystal", true),
        CRYSTAL("autoCrystal", true),
        HIT_CLICKS("autoHitCrystalClickSimulation", false),
        CRYSTAL_CLICKS("autoCrystalClickSimulation", false),
        SWORD("rightClickSword", true),
        TOTEM("rightClickTotem", true),
        CRYSTAL_START("rightClickCrystal", true),
        OTHER("rightClickOther", false),
        RETURN("returnToTotem", true),
        LEFT_CLICK("leftClickSetup", false),
        CHECK_PLACE("checkPlace", false),
        PREFER_BASE("preferExistingBase", true),
        SWITCH_DELAY("switchDelayTicks", 1, 1, 20),
        SWITCH_CHANCE("switchChancePercent", 100, 0, 100),
        BASE_DELAY("basePlaceDelayTicks", 1, 1, 20),
        BASE_CHANCE("basePlaceChancePercent", 100, 0, 100),
        PLACE_DELAY("placeDelayTicks", 1, 1, 20),
        PLACE_CHANCE("placeChancePercent", 100, 0, 100),
        BREAK_DELAY("breakDelayTicks", 1, 1, 20),
        BREAK_CHANCE("breakChancePercent", 100, 0, 100),
        STOP_ON_KILL("stopOnKill", false),
        DAMAGE_TICK("damageTick", false),
        ANTI_WEAKNESS("antiWeakness", false),
        SLIMES("attackSlimes", true),
        PUNCH("punchOnMiss", false),
        PARTICLES("particleChancePercent", 20, 0, 100);

        final String property;
        final int initial;
        final int minimum;
        final int maximum;

        Setting(String property, boolean initial) {
            this(property, initial ? 1 : 0, 0, 1);
        }

        Setting(String property, int initial, int minimum, int maximum) {
            this.property = property;
            this.initial = initial;
            this.minimum = minimum;
            this.maximum = maximum;
        }

        int read(String value) {
            if (value == null) return initial;
            String trimmed = value.strip();
            if (maximum == 1) {
                if ("true".equalsIgnoreCase(trimmed)) return 1;
                if ("false".equalsIgnoreCase(trimmed)) return 0;
                return initial;
            }
            try {
                return Math.clamp(Integer.parseInt(trimmed), minimum, maximum);
            } catch (NumberFormatException invalid) {
                return initial;
            }
        }

        String writable(int value) {
            return maximum == 1 ? Boolean.toString(value != 0) : Integer.toString(value);
        }
    }

    private final EnumMap<Setting, Integer> values;

    AutoHitCrystalSettings(Map<Setting, Integer> source) {
        values = new EnumMap<>(Setting.class);
        for (Setting option : Setting.values()) {
            values.put(option, Math.clamp(source.getOrDefault(option, option.initial), option.minimum, option.maximum));
        }
    }

    EnumMap<Setting, Integer> copyValues() { return new EnumMap<>(values); }

    private boolean enabled(Setting option) { return values.get(option) != 0; }
    boolean autoHitCrystal() { return enabled(Setting.HIT); }
    boolean autoCrystal() { return enabled(Setting.CRYSTAL); }
    boolean autoHitCrystalClickSimulation() { return enabled(Setting.HIT_CLICKS); }
    boolean autoCrystalClickSimulation() { return enabled(Setting.CRYSTAL_CLICKS); }
    boolean rightClickSword() { return enabled(Setting.SWORD); }
    boolean rightClickTotem() { return enabled(Setting.TOTEM); }
    boolean rightClickCrystal() { return enabled(Setting.CRYSTAL_START); }
    boolean rightClickOther() { return enabled(Setting.OTHER); }
    boolean returnToTotem() { return enabled(Setting.RETURN); }
    boolean leftClickSetup() { return enabled(Setting.LEFT_CLICK); }
    boolean checkPlace() { return enabled(Setting.CHECK_PLACE); }
    boolean preferExistingBase() { return enabled(Setting.PREFER_BASE); }
    boolean stopOnKill() { return enabled(Setting.STOP_ON_KILL); }
    boolean damageTick() { return enabled(Setting.DAMAGE_TICK); }
    boolean antiWeakness() { return enabled(Setting.ANTI_WEAKNESS); }
    boolean attackSlimes() { return enabled(Setting.SLIMES); }
    boolean punchOnMiss() { return enabled(Setting.PUNCH); }
    int particleChancePercent() { return values.get(Setting.PARTICLES); }
    int switchDelayTicks() { return values.get(Setting.SWITCH_DELAY); }
    int switchChancePercent() { return values.get(Setting.SWITCH_CHANCE); }
    int basePlaceDelayTicks() { return values.get(Setting.BASE_DELAY); }
    int basePlaceChancePercent() { return values.get(Setting.BASE_CHANCE); }
    int placeDelayTicks() { return values.get(Setting.PLACE_DELAY); }
    int placeChancePercent() { return values.get(Setting.PLACE_CHANCE); }
    int breakDelayTicks() { return values.get(Setting.BREAK_DELAY); }
    int breakChancePercent() { return values.get(Setting.BREAK_CHANCE); }

    private static final class ConfigStore {
        static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("autohitcrystal.properties");
        static Path existingFile() {
            return Files.notExists(FILE) ? FILE.resolveSibling("crystalcycle.properties") : FILE;
        }

        static volatile AutoHitCrystalSettings current = read(existingFile());
    }

    static AutoHitCrystalSettings load() { return ConfigStore.current; }

    private static Properties readProperties(Path path) throws IOException {
        Properties properties = new Properties();
        try (var reader = Files.newBufferedReader(path)) {
            properties.load(reader);
        } catch (NoSuchFileException missing) {
        }
        return properties;
    }

    static AutoHitCrystalSettings read(Path path) {
        try {
            Properties props = readProperties(path);
            EnumMap<Setting, Integer> loaded = new EnumMap<>(Setting.class);
            for (Setting option : Setting.values()) {
                String value = props.getProperty(option.property);
                if (value == null) {
                    value = switch (option) {
                        case HIT -> props.getProperty("enableUseSetup", props.getProperty("enableSwordUseSetup"));
                        case CRYSTAL_START -> props.getProperty("rightClickOther");
                        case BASE_DELAY -> props.getProperty("placeDelayTicks");
                        default -> null;
                    };
                }
                loaded.put(option, option.read(value));
            }
            return new AutoHitCrystalSettings(loaded);
        } catch (IOException | IllegalArgumentException | SecurityException ex) {
            System.getLogger("Auto Hit Crystal").log(System.Logger.Level.WARNING, "Unable to read " + path.getFileName(), ex);
            return new AutoHitCrystalSettings(Map.of());
        }
    }

    static synchronized void save(AutoHitCrystalSettings value) throws IOException {
        Path path = ConfigStore.FILE;
        Files.createDirectories(path.getParent());
        Properties properties;
        try {
            properties = readProperties(ConfigStore.existingFile());
        } catch (IllegalArgumentException malformed) {
            properties = new Properties();
        }
        for (Setting option : Setting.values()) {
            properties.setProperty(option.property, option.writable(value.values.get(option)));
        }
        Path temporary = Files.createTempFile(path.getParent(), "autohitcrystal-", ".tmp");
        try {
            try (var writer = Files.newBufferedWriter(temporary)) {
                properties.store(writer, "Auto Hit Crystal settings");
            }
            try {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
            ConfigStore.current = value;
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
