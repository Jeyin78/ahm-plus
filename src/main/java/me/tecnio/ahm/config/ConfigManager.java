package me.tecnio.ahm.config;

import com.google.common.collect.Maps;
import lombok.Getter;
import lombok.SneakyThrows;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.api.CheckManager;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Getter
public final class ConfigManager {

    // Read from packet threads, written from the main thread.
    private final Map<String, Boolean> enabledMap = new ConcurrentHashMap<>();
    private final Map<String, Boolean> punishMap = Maps.newHashMap();
    private final Map<String, Integer> maxViolationsMap = Maps.newHashMap();

    private final Map<String, List<String>> commandsMap = Maps.newHashMap();
    private final Map<String, Boolean> setbackMap = Maps.newHashMap();

    private String alertFormat, alertClickCommand, alertSound, banBroadcast;
    private int autoClickerMaxCps, violationResetMinutes;
    private double maxHorizontalSpeed, maxVerticalSpeed, yPortMaxHorizontal, yPortMaxVertical;
    private String violationResetMessage;
    private List<String> alertHover;

    @SneakyThrows
    public void generate() {
        final JavaPlugin plugin = AntiHaxerman.get().getPlugin();
        final FileConfiguration config = plugin.getConfig();
        final List<Class<?>> checks = AntiHaxerman.get(CheckManager.class).getChecks();

        plugin.saveDefaultConfig();

        for (final Class<?> check : checks) {
            final CheckManifest info = check.getAnnotation(CheckManifest.class);

            if (info == null) break;

            final String name = info.name();
            final String type = info.type();
            final int threshold = info.threshold();

            final String header = "checks." + name + "." + type;

            // Added separately so that existing config files get the new option too.
            final boolean setbackDefault = name.equalsIgnoreCase("Flight") || name.equalsIgnoreCase("Speed");

            if (config.contains(header)) {
                write(header + ".setback", setbackDefault);
                continue;
            }

            write(header, "");

            final String enabled = header + ".enabled";
            final String banning = header + ".punish";
            final String maxVl = header + ".max-vl";

            write(enabled, true);
            // The newer checks only alert until you have tested them.
            write(banning, !name.equals("FastBreak") && !name.equals("BedAura")
                    && !(name.equals("Speed") && (type.equals("C") || type.equals("D") || type.equals("E")))
                    && !(name.equals("Scaffold") && !type.equals("A")));
            write(maxVl, threshold);
            write(header + ".setback", setbackDefault);

            final String commands = header + ".commands";

            write(commands, Collections.singletonList("ban %player% Cheating"));
        }

        write("checks.AutoClicker.A.max-cps", 20);

        write("alerts.format", "&7[&4AHM&7] &c%player% &7failed &c%check% &7(&cType %type%&7) &cx%vl%%dev%");
        write("alerts.hover", Arrays.asList(
                "&c%description%",
                " ",
                "&7%debug%",
                " ",
                "&cPing: &7%ping%ms &cMaxVl: &7%maxvl% &cState: &7%state%"
        ));
        write("alerts.click-command", "/tp %player%");
        write("alerts.sound", "ORB_PICKUP");
        write("violations.reset-minutes", 8);
        write("violations.reset-message", "&7[&4AHM&7] &7All violation levels have been reset.");
        write("checks.Speed.E.max-horizontal", 0.45D);
        write("checks.Speed.E.max-vertical", 0.15D);
        write("checks.Speed.C.max-speed", 1.0D);
        write("checks.Speed.D.max-speed", 0.6D);

        final List<String> broadcast = Arrays.asList(
                "&7&m----------------------------------------",
                "&7[&4AHM&7] &c%player% &7was banned for cheating.",
                "&7&m----------------------------------------"
        );

        // Replace the old one-line default, but keep a message you have changed yourself.
        if ("&8[&4AHM&8] &c%player% &7was banned for cheating.".equals(config.get("punishment.ban-broadcast"))) {
            config.set("punishment.ban-broadcast", broadcast);
        }

        write("punishment.ban-broadcast", broadcast);

        plugin.saveConfig();
        plugin.reloadConfig();
    }

    @SneakyThrows
    public void load() {
        final JavaPlugin plugin = AntiHaxerman.get().getPlugin();
        final FileConfiguration config = plugin.getConfig();

        final List<Class<?>> checks = AntiHaxerman.get(CheckManager.class).getChecks();

        plugin.saveDefaultConfig();

        this.autoClickerMaxCps = config.getInt("checks.AutoClicker.A.max-cps", 20);
        this.alertFormat = config.getString("alerts.format");
        this.alertHover = config.getStringList("alerts.hover");
        this.alertClickCommand = config.getString("alerts.click-command");
        this.alertSound = config.getString("alerts.sound");
        this.banBroadcast = config.isList("punishment.ban-broadcast")
                ? String.join("\n", config.getStringList("punishment.ban-broadcast"))
                : config.getString("punishment.ban-broadcast");
        this.maxHorizontalSpeed = config.getDouble("checks.Speed.C.max-speed", 1.0D);
        this.maxVerticalSpeed = config.getDouble("checks.Speed.D.max-speed", 0.6D);
        this.violationResetMinutes = config.getInt("violations.reset-minutes", 8);
        this.violationResetMessage = config.getString("violations.reset-message");
        this.yPortMaxHorizontal = config.getDouble("checks.Speed.E.max-horizontal", 0.45D);
        this.yPortMaxVertical = config.getDouble("checks.Speed.E.max-vertical", 0.15D);

        for (final Class<?> check : checks) {
            final CheckManifest info = check.getAnnotation(CheckManifest.class);

            final String name = info.name();
            final String type = info.type();

            final String header = "checks." + name + "." + type;
            final String checkId = name + "." + type;

            final String enabled = header + ".enabled";
            final String banning = header + ".punish";
            final String maxVl = header + ".max-vl";

            this.enabledMap.put(checkId, config.getBoolean(enabled));
            this.punishMap.put(checkId, config.getBoolean(banning));
            this.maxViolationsMap.put(checkId, config.getInt(maxVl));

            final String commands = header + ".commands";

            this.commandsMap.put(checkId, config.getStringList(commands));
            this.setbackMap.put(checkId, config.getBoolean(header + ".setback"));
        }
    }

    public boolean isEnabled(final String checkId) {
        return this.enabledMap.getOrDefault(checkId, true);
    }

    public void setEnabled(final String checkId, final boolean enabled) {
        final JavaPlugin plugin = AntiHaxerman.get().getPlugin();

        this.enabledMap.put(checkId, enabled);

        plugin.getConfig().set("checks." + checkId + ".enabled", enabled);
        plugin.saveConfig();
    }

    private void write(final String header, final Object value) {
        final JavaPlugin plugin = AntiHaxerman.get().getPlugin();

        if (plugin.getConfig().contains(header)) return;

        plugin.getConfig().set(header, value);
    }
}
