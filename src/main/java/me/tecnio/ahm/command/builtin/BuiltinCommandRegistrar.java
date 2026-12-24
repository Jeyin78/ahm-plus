package me.tecnio.ahm.command.builtin;

import me.tecnio.ahm.util.Compat;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.logging.Logger;

/**
 * Puts /ahm into the server's command map without the command manager library.
 */
public final class BuiltinCommandRegistrar {

    private BuiltinCommandRegistrar() {
    }

    public static boolean register(final List<Object> handlers, final Function<String, List<String>> completions,
                                   final Logger logger) {
        final BuiltinCommands commands = new BuiltinCommands(handlers, new BuiltinCommands.Environment() {
            @Override
            public Player findPlayer(final String name) {
                for (final Player player : Compat.onlinePlayers()) {
                    if (player.getName().equalsIgnoreCase(name)) return player;
                }

                return null;
            }

            @Override
            public List<String> onlinePlayers() {
                final List<String> names = new ArrayList<>();
                Compat.onlinePlayers().forEach(player -> names.add(player.getName()));
                return names;
            }

            @Override
            public List<String> completion(final String id) {
                return completions.apply(id);
            }
        }, logger);

        try {
            final CommandMap map = commandMap();

            map.register("antihaxerman", new Command("ahm", "AntiHaxerman commands", "/ahm", Collections.emptyList()) {
                @Override
                public boolean execute(final CommandSender sender, final String label, final String[] args) {
                    return commands.execute(sender, args);
                }

                @Override
                public List<String> tabComplete(final CommandSender sender, final String alias, final String[] args) {
                    return commands.tabComplete(sender, args);
                }
            });

            logger.info("Registered /ahm with " + commands.size() + " subcommands (built-in handler).");

            return true;
        } catch (final ReflectiveOperationException | RuntimeException e) {
            logger.severe("Could not register /ahm: " + e);
            return false;
        }
    }

    // Most servers have a public getCommandMap(). Some forks only have the field.
    private static CommandMap commandMap() throws ReflectiveOperationException {
        final Object server = Bukkit.getServer();

        try {
            return (CommandMap) server.getClass().getMethod("getCommandMap").invoke(server);
        } catch (final NoSuchMethodException e) {
            final java.lang.reflect.Field field = server.getClass().getDeclaredField("commandMap");
            field.setAccessible(true);

            return (CommandMap) field.get(server);
        }
    }
}
