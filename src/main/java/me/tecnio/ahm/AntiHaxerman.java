package me.tecnio.ahm;

import me.tecnio.ahm.util.Compat;
import cc.ghast.packet.PacketAPI;
import cc.ghast.packet.PacketManager;
import co.aikar.commands.PaperCommandManager;
import lombok.Getter;
import me.tecnio.ahm.alert.AlertManager;
import me.tecnio.ahm.check.api.CheckManager;
import me.tecnio.ahm.command.AntiHaxermanCommand;
import me.tecnio.ahm.command.builtin.BuiltinCommandRegistrar;
import me.tecnio.ahm.command.impl.AlertsCommand;
import me.tecnio.ahm.command.impl.ChecksCommand;
import me.tecnio.ahm.command.impl.DefaultCommand;
import me.tecnio.ahm.command.impl.GuiCommand;
import me.tecnio.ahm.command.impl.ReloadCommand;
import me.tecnio.ahm.command.impl.LogsCommand;
import me.tecnio.ahm.command.impl.SetVlCommand;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.alert.LogManager;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.scheduler.BukkitTask;
import java.io.File;
import java.io.IOException;
import java.util.UUID;
import java.util.Map;
import java.util.HashMap;
import me.tecnio.ahm.command.impl.InfoCommand;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.data.tracker.impl.ConnectionTracker;
import me.tecnio.ahm.data.PlayerDataManager;
import me.tecnio.ahm.util.string.ChatUtil;
import me.tecnio.ahm.gui.ChecksGui;
import me.tecnio.ahm.listener.bukkit.AttackListener;
import me.tecnio.ahm.listener.bukkit.BrandListener;
import me.tecnio.ahm.listener.bukkit.BreakListener;
import me.tecnio.ahm.listener.bukkit.RegistrationListener;
import me.tecnio.ahm.listener.network.NetworkListener;
import me.tecnio.ahm.listener.network.PacketPatch;
import me.tecnio.ahm.util.registry.ServiceRegistry;
import me.tecnio.ahm.util.registry.ServiceRegistryImpl;
import org.bstats.bukkit.Metrics;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Arrays;
import java.util.logging.Logger;

@Getter
public enum AntiHaxerman {

    INSTANCE;

    public static final boolean TEST_MODE = false;

    private final Logger logger = Logger.getLogger("ahm");

    private final ServiceRegistry serviceRegistry = new ServiceRegistryImpl();

    @Getter
    private JavaPlugin plugin;

    private BukkitTask violationResetTask;

    private PlayerDataManager dataManager;
    private CheckManager checkManager;
    private ConfigManager configManager;
    private AlertManager alertManager;

    public void start(final JavaPlugin plugin) {
        this.plugin = plugin;

        if (!Bukkit.getVersion().contains("1.8.8") && !Bukkit.getVersion().contains("1.7.10")) {
            logger.severe("AntiHaxerman is only compatible with 1.8.8 and 1.7.10 servers.");
            logger.severe("AntiHaxerman is only compatible with 1.8.8 and 1.7.10 servers.");
            logger.severe("AntiHaxerman is only compatible with 1.8.8 and 1.7.10 servers.");

            Bukkit.getPluginManager().disablePlugin(this.plugin);

            return;
        }

        registerMetrics();
        registerManagers();

        // The built-in handler goes first so that /ahm exists even if a later step fails.
        // The command library keeps its original place at the end.
        final boolean builtin = this.serviceRegistry.getOrNull(PaperCommandManager.class) == null;
        if (builtin) registerCommands();

        registerConfiguration();
        registerListeners();
        registerPacketAPI();

        if (!builtin) registerCommands();
        scheduleViolationReset();
        scheduleTransactionTimeout();
        schedulePingLimit();
    }

    public void end() {
        final ChecksGui gui = this.serviceRegistry.getOrNull(ChecksGui.class);
        if (gui != null) gui.closeAll();

        final LogManager logs = this.serviceRegistry.getOrNull(LogManager.class);
        if (logs != null) logs.shutdown();

        terminateManagers();
    }

    /**
     * Re-reads config.yml. Throws without changing anything if the file is not valid YAML.
     */
    public void reload() throws IOException, InvalidConfigurationException {
        new YamlConfiguration().load(new File(this.plugin.getDataFolder(), "config.yml"));

        this.plugin.reloadConfig();
        registerConfiguration();

        if (this.violationResetTask != null) this.violationResetTask.cancel();
        this.violationResetTask = null;
        scheduleViolationReset();
    }

    // Players with a ping over the limit for too long are kicked. Checked twice a second.
    private void schedulePingLimit() {
        final Map<UUID, Long> since = new HashMap<>();

        Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
            final ConfigManager config = get(ConfigManager.class);
            final long now = System.currentTimeMillis();

            since.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);

            if (!config.isPingLimitEnabled() || config.getMaxPing() <= 0) {
                since.clear();
                return;
            }

            Compat.onlinePlayers().forEach(player -> {
                final PlayerData data = get(PlayerDataManager.class).get(player.getUniqueId());
                if (data == null) return;

                if (data.getConnectionTracker().getTransactionPing() <= config.getMaxPing()) {
                    since.remove(player.getUniqueId());
                    return;
                }

                final long start = since.computeIfAbsent(player.getUniqueId(), id -> now);

                if (now - start > config.getMaxPingSeconds() * 1000L) {
                    since.remove(player.getUniqueId());
                    player.kickPlayer(ChatUtil.translate(config.getPingMessage()));
                }
            });
        }, 10L, 10L);
    }

    // Kicks players who stopped answering transactions. Runs every second.
    private void scheduleTransactionTimeout() {
        Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
            final ConfigManager config = get(ConfigManager.class);
            final long timeout = config.getTransactionTimeoutSeconds() * 1000L;

            if (timeout <= 0) return;

            final long now = System.currentTimeMillis();

            Compat.onlinePlayers().forEach(player -> {
                final PlayerData data = get(PlayerDataManager.class).get(player.getUniqueId());
                if (data == null) return;

                final ConnectionTracker connection = data.getConnectionTracker();

                // A transaction is waiting for an answer, and none has come back for too long.
                if (connection.getLastTransactionSent() > connection.getLastTransaction()
                        && now - connection.getLastTransaction() > timeout) {
                    player.kickPlayer(ChatUtil.translate(config.getTransactionTimeoutMessage()));
                }
            });
        }, 20L, 20L);
    }

    // Bukkit cancels the task when the plugin is disabled.
    private void scheduleViolationReset() {
        final int minutes = get(ConfigManager.class).getViolationResetMinutes();
        if (minutes <= 0) return;

        final long period = minutes * 60L * 20L;

        this.violationResetTask = Bukkit.getScheduler().runTaskTimer(this.plugin, this::resetViolations, period, period);
    }

    private void resetViolations() {
        Compat.onlinePlayers().forEach(player -> {
            final PlayerData data = get(PlayerDataManager.class).get(player.getUniqueId());

            if (data != null) data.getChecks().forEach(check -> check.setViolations(0));
        });

        final String message = get(ConfigManager.class).getViolationResetMessage();
        if (message == null || message.isEmpty()) return;

        // Only staff who have alerts turned on see this.
        get(AlertManager.class).getPlayers().forEach(data -> {
            if (data.getPlayer().isOnline()) data.getPlayer().sendMessage(ChatUtil.translate(message));
        });
    }

    private void registerMetrics() {
        System.setProperty("bstats.relocatecheck", "false");

        try {
            new Metrics(this.plugin, 11350);
        } catch (final Throwable ignored) {
            // Statistics are optional.
        }
    }

    private void registerManagers() {
        install(CheckManager.class, new CheckManager());
        install(ConfigManager.class, new ConfigManager());
        install(PlayerDataManager.class, new PlayerDataManager());
        install(AlertManager.class, new AlertManager());
        install(ChecksGui.class, new ChecksGui());
        install(BrandListener.class, new BrandListener());
        install(LogManager.class, new LogManager(this.plugin.getDataFolder(), this.logger));

        // The command library is not used on 1.7.10, where it does not list the commands.
        // If it cannot start anywhere else, the built-in handler takes over.
        if (Bukkit.getVersion().contains("1.7.10")) {
            this.logger.info("Using the built-in command handler.");
        } else {
            try {
                install(PaperCommandManager.class, new PaperCommandManager(this.plugin));
            } catch (final Throwable e) {
                this.logger.warning("The command library could not start (" + e + "). Using the built-in handler.");
            }
        }
    }

    private void registerConfiguration() {
        final ConfigManager config = get(ConfigManager.class);

        config.generate();
        config.load();
    }

    private void registerListeners() {
        Bukkit.getPluginManager().registerEvents(new RegistrationListener(), this.plugin);
        Bukkit.getPluginManager().registerEvents(get(ChecksGui.class), this.plugin);
        Bukkit.getPluginManager().registerEvents(new BreakListener(), this.plugin);
        Bukkit.getPluginManager().registerEvents(new AttackListener(), this.plugin);
        Bukkit.getPluginManager().registerEvents(get(BrandListener.class), this.plugin);
        Bukkit.getMessenger().registerIncomingPluginChannel(this.plugin, BrandListener.CHANNEL, get(BrandListener.class));
    }

    private void registerPacketAPI() {
        PacketManager.INSTANCE.init(this.plugin);
        PacketPatch.skipChunkPackets(this.logger);
        PacketAPI.addListener(new NetworkListener());
    }

    // Online players first, then anyone who only has a log file.
    private java.util.List<String> logPlayerNames() {
        final java.util.Set<String> names = new java.util.LinkedHashSet<>();
        final java.util.Set<String> seen = new java.util.HashSet<>();

        Compat.onlinePlayers().forEach(player -> {
            names.add(player.getName());
            seen.add(player.getName().toLowerCase(java.util.Locale.ROOT));
        });

        get(LogManager.class).names().forEach(name -> {
            if (seen.add(name)) names.add(name);
        });

        return new java.util.ArrayList<>(names);
    }

    private java.util.List<String> checkNames() {
        final java.util.List<String> names = new java.util.ArrayList<>();

        get(CheckManager.class).getChecks().forEach(type -> {
            final CheckManifest info = type.getAnnotation(CheckManifest.class);
            names.add(info.name() + info.type());
        });

        return names;
    }

    private void registerCommands() {
        final java.util.List<AntiHaxermanCommand> commands = Arrays.asList(
                new DefaultCommand(),
                new AlertsCommand(),
                new InfoCommand(),
                new ChecksCommand(),
                new GuiCommand(),
                new ReloadCommand(),
                new LogsCommand(),
                new SetVlCommand()
        );

        final PaperCommandManager manager = this.serviceRegistry.getOrNull(PaperCommandManager.class);

        if (manager == null) {
            try {
                BuiltinCommandRegistrar.register(new java.util.ArrayList<Object>(commands), id -> id.equals("logplayers") ? logPlayerNames()
                        : id.equals("checks") ? checkNames() : java.util.Collections.<String>emptyList(), this.logger);
            } catch (final Throwable e) {
                this.logger.severe("The commands could not be registered: " + e);
            }

            return;
        }

        manager.enableUnstableAPI("help");

        manager.getCommandCompletions().registerCompletion("logplayers", context -> logPlayerNames());
        manager.getCommandCompletions().registerCompletion("checks", context -> checkNames());

        commands.forEach(manager::registerCommand);
    }

    private void terminateManagers() {
        this.dataManager = null;
        this.checkManager = null;
        this.alertManager = null;
        this.configManager = null;
    }

    public static AntiHaxerman get() {
        return INSTANCE;
    }

    public static <T> T install(final Class<T> key, final T service) {
        return INSTANCE.serviceRegistry.put(key, service);
    }

    public static <T> T get(final Class<T> tClass) {
        return INSTANCE.serviceRegistry.get(tClass);
    }
}