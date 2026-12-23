package me.tecnio.ahm.config;

import lombok.Getter;
import lombok.SneakyThrows;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.api.CheckManager;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import org.bukkit.configuration.ConfigurationSection;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Getter
public final class ConfigManager {

    // Read from packet threads, written from the main thread.
    private final Map<String, Boolean> enabledMap = new ConcurrentHashMap<>();
    private final Map<String, Boolean> punishMap = new ConcurrentHashMap<>();
    private final Map<String, Integer> maxViolationsMap = new ConcurrentHashMap<>();

    private final Map<String, List<String>> commandsMap = new ConcurrentHashMap<>();
    private final Map<String, Boolean> setbackMap = new ConcurrentHashMap<>();

    private String alertFormat, alertClickCommand, alertSound, banBroadcast;
    private int autoClickerMaxCps, violationResetMinutes;
    private double maxHorizontalSpeed, maxVerticalSpeed, maxWaterHorizontal, maxWaterVertical, maxTeleportSpeed,
            maxReach, hitboxReach, hitboxExpand, highJumpTolerance;
    private int hitboxBuffer, waterGraceF, waterBufferF, waterGraceG, waterBufferG;
    private boolean groundSpoofCExemptPlacing;
    private int autoClickerWindow, teleportExemptMs, transactionTimeoutSeconds;
    private String transactionTimeoutMessage, pingMessage;
    private int maxPing, maxPingSeconds, sprintGraceTicks;
    private boolean pingLimitEnabled, noSlowExemptDrop;
    private int lagGapMs, lagBurst, lagWindowMs, clickSamples, clickMaxDelay;
    private double lagDistance, maxScaffoldRotation, maxScaffoldYaw, maxScaffoldPitch, clickMaxDeviation;
    private int scaffoldWindow, scaffoldBuffer;
    private String violationResetMessage;
    private List<String> alertHover;

    @SneakyThrows
    public void generate() {
        final JavaPlugin plugin = AntiHaxerman.get().getPlugin();
        final FileConfiguration config = plugin.getConfig();
        final List<Class<?>> checks = AntiHaxerman.get(CheckManager.class).getChecks();

        plugin.saveDefaultConfig();

        // Carries the settings of the old Reach A section over to its new name.
        final ConfigurationSection oldReach = config.getConfigurationSection("checks.Reach.A");

        if (oldReach != null && !config.contains("checks.Hitbox.B")) {
            oldReach.getValues(false).forEach((key, value) -> config.set("checks.Hitbox.B." + key, value));
            config.set("checks.Reach", null);
        }

        // FakelagA became HitboxB.
        final ConfigurationSection oldFakelag = config.getConfigurationSection("checks.Fakelag.A");

        if (oldFakelag != null && !config.contains("checks.Hitbox.B")) {
            oldFakelag.getValues(false).forEach((key, value) -> config.set("checks.Hitbox.B." + key, value));
        }

        config.set("checks.Fakelag", null);

        for (final Class<?> check : checks) {
            final CheckManifest info = check.getAnnotation(CheckManifest.class);

            if (info == null) break;

            final String name = info.name();
            final String type = info.type();
            final int threshold = info.threshold();

            final String header = "checks." + name + "." + type;

            // Added separately so that existing config files get the new option too.
            final boolean setbackDefault = false;

            if (config.contains(header)) {
                write(header + ".setback", setbackDefault);
                continue;
            }

            write(header, "");

            final String enabled = header + ".enabled";
            final String banning = header + ".punish";
            final String maxVl = header + ".max-vl";

            final boolean disabled = Arrays.asList("Velocity.C", "Aura.B", "AutoClicker.B", "Protocol.H", "Flight.E")
                    .contains(name + "." + type);
            write(enabled, !disabled);
            write(banning, true);
            write(maxVl, threshold);
            write(header + ".setback", setbackDefault);

            final String commands = header + ".commands";

            write(commands, Collections.singletonList("ban %player% Cheating"));
        }

        write("checks.AutoClicker.A.max-cps", 25);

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
        write("checks.Interact.F.max-speed", 0.16D);
        write("checks.Interact.G.max-speed", 0.18D);
        write("checks.Hitbox.B.max-distance", 5.0D);
        write("checks.Hitbox.A.reach", 3.0D);
        write("checks.Hitbox.A.expand", 0.0D);
        write("checks.Hitbox.A.buffer", 2);
        write("checks.AutoClicker.B.window-ticks", 2);
        write("checks.GroundSpoof.C.exempt-placing", true);
        write("checks.Flight.E.tolerance", 0.3D);
        write("checks.NoSlow.A.exempt-drop", true);
        write("checks.Hitbox.C.min-gap-ms", 250);
        write("checks.Hitbox.C.min-burst", 5);
        write("checks.Hitbox.C.burst-window-ms", 40);
        write("checks.Hitbox.C.min-distance", 1.0D);
        write("checks.Scaffold.G.max-rotation", 70.0D);
        write("checks.Scaffold.G.max-yaw", 0.0D);
        write("checks.Scaffold.G.max-pitch", 0.0D);
        write("checks.Scaffold.G.window-ticks", 1);
        write("checks.Scaffold.G.buffer", 2);
        write("checks.AutoClicker.C.samples", 30);
        write("checks.AutoClicker.C.max-deviation", 0.4D);
        write("checks.AutoClicker.C.max-delay-ticks", 4);
        write("ping-limit.enabled", false);
        write("ping-limit.max-ping", 500);
        write("ping-limit.seconds", 1);
        write("ping-limit.message", "&cYour ping is too high.");
        write("checks.Speed.B.sprint-grace-ticks", 2);
        write("transaction-timeout.seconds", 30);
        write("transaction-timeout.message", "&cTimed out.");
        write("teleport-exempt-ms", 1000);
        write("checks.Interact.F.grace-ticks", 10);
        write("checks.Interact.F.buffer", 5);
        write("checks.Interact.G.grace-ticks", 10);
        write("checks.Interact.G.buffer", 2);
        write("checks.Speed.C.max-speed", 1.0D);
        write("checks.Speed.F.max-speed", 1.5D);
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

        // Runs once, so changes made afterwards are kept.
        if (config.getInt("config-version", 0) < 1) {
            for (final Class<?> check : checks) {
                final CheckManifest info = check.getAnnotation(CheckManifest.class);
                final String header = "checks." + info.name() + "." + info.type();

                config.set(header + ".punish", true);

                if (config.getStringList(header + ".commands").isEmpty()) {
                    config.set(header + ".commands", Collections.singletonList("ban %player% Cheating"));
                }
            }

            config.set("checks.Velocity.C.enabled", false);
            config.set("config-version", 1);
        }

        // Turns setbacks off once on existing configs. Later changes are kept.
        if (config.getInt("config-version", 0) < 2) {
            for (final Class<?> check : checks) {
                final CheckManifest info = check.getAnnotation(CheckManifest.class);

                config.set("checks." + info.name() + "." + info.type() + ".setback", false);
            }

            config.set("config-version", 2);
        }

        if (config.getInt("config-version", 0) < 3) {
            for (final String id : Arrays.asList("Aura.B", "GroundSpoof.A", "Interact.F")) {
                config.set("checks." + id + ".enabled", false);
            }

            config.set("config-version", 3);
        }

        // GroundSpoof C now bans at 20 VL instead of 5. Runs once.
        if (config.getInt("config-version", 0) < 4) {
            config.set("checks.GroundSpoof.C.max-vl", 20);
            config.set("config-version", 4);
        }

        if (config.getInt("config-version", 0) < 5) {
            config.set("checks.AutoClicker.B.detect-double-click", null);
            config.set("config-version", 5);
        }

        if (config.getInt("config-version", 0) < 6) {
            config.set("checks.GroundSpoof.A.enabled", true);
            config.set("checks.Interact.F.enabled", true);
            config.set("checks.Interact.A.max-vl", 5);
            config.set("config-version", 6);
        }

        if (config.getInt("config-version", 0) < 7) {
            config.set("checks.AutoClicker.A.max-cps", 25);
            config.set("checks.AutoClicker.B.enabled", false);
            config.set("checks.AutoClicker.C", null);

            if (config.getDouble("checks.Flight.E.tolerance", 0.1D) <= 0.1D) {
                config.set("checks.Flight.E.tolerance", 0.3D);
            }

            config.set("config-version", 7);
        }

        if (config.getInt("config-version", 0) < 8) {
            config.set("checks.Protocol.H.enabled", false);
            config.set("config-version", 8);
        }

        if (config.getInt("config-version", 0) < 9) {
            config.set("checks.Flight.E.enabled", false);
            config.set("config-version", 9);
        }

        // The ping limit is now opt-in.
        if (config.getInt("config-version", 0) < 10) {
            config.set("ping-limit.enabled", false);
            config.set("config-version", 10);
        }

        // SpeedB kicks instead of banning while its sprint false flags are being sorted out.
        if (config.getInt("config-version", 0) < 11) {
            final List<String> commands = config.getStringList("checks.Speed.B.commands");

            if (commands.size() == 1 && commands.get(0).startsWith("ban ")) {
                config.set("checks.Speed.B.commands", Collections.singletonList("kick %player% Invalid movement"));
            }

            config.set("config-version", 11);
        }

        // Without this, settings that only exist in the default config inside the jar are never
        // written to the file, so they cannot be edited (alerts, ping limit, and so on).
        config.options().copyDefaults(true);

        plugin.saveConfig();
        plugin.reloadConfig();
    }

    @SneakyThrows
    public void load() {
        final JavaPlugin plugin = AntiHaxerman.get().getPlugin();
        final FileConfiguration config = plugin.getConfig();

        final List<Class<?>> checks = AntiHaxerman.get(CheckManager.class).getChecks();

        plugin.saveDefaultConfig();

        this.autoClickerMaxCps = config.getInt("checks.AutoClicker.A.max-cps", 25);
        this.alertFormat = config.getString("alerts.format");
        this.alertHover = config.getStringList("alerts.hover");
        this.alertClickCommand = config.getString("alerts.click-command");
        this.alertSound = config.getString("alerts.sound");
        this.banBroadcast = config.isList("punishment.ban-broadcast")
                ? String.join("\n", config.getStringList("punishment.ban-broadcast"))
                : config.getString("punishment.ban-broadcast");
        this.maxHorizontalSpeed = config.getDouble("checks.Speed.C.max-speed", 1.0D);
        this.maxVerticalSpeed = config.getDouble("checks.Speed.D.max-speed", 0.6D);
        this.pingLimitEnabled = config.getBoolean("ping-limit.enabled", false);
        this.maxPing = Math.max(0, config.getInt("ping-limit.max-ping", 500));
        this.maxPingSeconds = Math.max(0, config.getInt("ping-limit.seconds", 1));
        this.pingMessage = config.getString("ping-limit.message");
        this.sprintGraceTicks = Math.max(0, config.getInt("checks.Speed.B.sprint-grace-ticks", 2));
        this.lagGapMs = Math.max(1, config.getInt("checks.Hitbox.C.min-gap-ms", 250));
        this.lagBurst = Math.max(2, config.getInt("checks.Hitbox.C.min-burst", 5));
        this.lagWindowMs = Math.max(1, config.getInt("checks.Hitbox.C.burst-window-ms", 40));
        this.lagDistance = config.getDouble("checks.Hitbox.C.min-distance", 1.0D);
        this.maxScaffoldYaw = config.getDouble("checks.Scaffold.G.max-yaw", 0.0D);
        this.maxScaffoldPitch = config.getDouble("checks.Scaffold.G.max-pitch", 0.0D);
        this.scaffoldWindow = Math.max(1, Math.min(10, config.getInt("checks.Scaffold.G.window-ticks", 1)));
        this.scaffoldBuffer = Math.max(1, config.getInt("checks.Scaffold.G.buffer", 2));
        this.maxScaffoldRotation = config.getDouble("checks.Scaffold.G.max-rotation", 70.0D);
        this.clickSamples = Math.max(10, config.getInt("checks.AutoClicker.C.samples", 30));
        this.clickMaxDeviation = config.getDouble("checks.AutoClicker.C.max-deviation", 0.4D);
        this.clickMaxDelay = Math.max(1, config.getInt("checks.AutoClicker.C.max-delay-ticks", 4));
        this.noSlowExemptDrop = config.getBoolean("checks.NoSlow.A.exempt-drop", true);
        this.teleportExemptMs = Math.max(0, config.getInt("teleport-exempt-ms", 1000));
        this.highJumpTolerance = Math.max(0.0D, config.getDouble("checks.Flight.E.tolerance", 0.3D));
        this.transactionTimeoutSeconds = Math.max(0, config.getInt("transaction-timeout.seconds", 30));
        this.transactionTimeoutMessage = config.getString("transaction-timeout.message");
        this.autoClickerWindow = Math.max(1, config.getInt("checks.AutoClicker.B.window-ticks", 2));
        this.groundSpoofCExemptPlacing = config.getBoolean("checks.GroundSpoof.C.exempt-placing", true);
        this.waterGraceF = config.getInt("checks.Interact.F.grace-ticks", 10);
        this.waterBufferF = config.getInt("checks.Interact.F.buffer", 5);
        this.waterGraceG = config.getInt("checks.Interact.G.grace-ticks", 10);
        this.waterBufferG = config.getInt("checks.Interact.G.buffer", 2);
        this.maxReach = config.getDouble("checks.Hitbox.B.max-distance", 5.0D);
        this.hitboxReach = config.getDouble("checks.Hitbox.A.reach", 3.0D);
        // Shrinking much further than this would leave no hitbox at all.
        this.hitboxExpand = Math.max(-0.3D, config.getDouble("checks.Hitbox.A.expand", 0.0D));
        this.hitboxBuffer = config.getInt("checks.Hitbox.A.buffer", 2);
        this.maxTeleportSpeed = config.getDouble("checks.Speed.F.max-speed", 1.5D);
        this.maxWaterHorizontal = config.getDouble("checks.Interact.F.max-speed", 0.16D);
        this.maxWaterVertical = config.getDouble("checks.Interact.G.max-speed", 0.18D);
        this.violationResetMinutes = config.getInt("violations.reset-minutes", 8);
        this.violationResetMessage = config.getString("violations.reset-message");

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

    public void setPunishing(final String checkId, final boolean punish) {
        final JavaPlugin plugin = AntiHaxerman.get().getPlugin();

        this.punishMap.put(checkId, punish);

        plugin.getConfig().set("checks." + checkId + ".punish", punish);
        plugin.saveConfig();
    }

    public void setSetback(final String checkId, final boolean setback) {
        final JavaPlugin plugin = AntiHaxerman.get().getPlugin();

        this.setbackMap.put(checkId, setback);

        plugin.getConfig().set("checks." + checkId + ".setback", setback);
        plugin.saveConfig();
    }

    public int getMaxVl(final String checkId) {
        return this.maxViolationsMap.getOrDefault(checkId, 20);
    }

    public void setMaxVl(final String checkId, final int maxVl) {
        final JavaPlugin plugin = AntiHaxerman.get().getPlugin();

        this.maxViolationsMap.put(checkId, maxVl);

        plugin.getConfig().set("checks." + checkId + ".max-vl", maxVl);
        plugin.saveConfig();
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
