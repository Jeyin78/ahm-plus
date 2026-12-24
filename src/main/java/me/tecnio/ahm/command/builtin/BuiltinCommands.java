package me.tecnio.ahm.command.builtin;

import co.aikar.commands.annotation.CommandCompletion;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Default;
import co.aikar.commands.annotation.Description;
import co.aikar.commands.annotation.HelpCommand;
import co.aikar.commands.annotation.Name;
import co.aikar.commands.annotation.Subcommand;
import co.aikar.commands.bukkit.contexts.OnlinePlayer;
import me.tecnio.ahm.util.string.ChatUtil;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * A small stand-in for the command manager, for servers where that library does not work.
 * It reads the same annotations from the same command classes, so both behave the same way.
 */
public final class BuiltinCommands {

    /** What the commands need from the server. */
    public interface Environment {

        Player findPlayer(String name);

        List<String> onlinePlayers();

        /** Values for a completion such as {@code logplayers}. */
        List<String> completion(String id);
    }

    private static final String LINE = "&7&m-------------------------------------------------";

    // Command syntax, since parameter names are not kept in compiled code.
    private static final String[][] SYNTAX = {
            {"logs", "<player> [page]"}, {"setvl", "<check> <vl>"}, {"checks", "<player>"}, {"info", "<player>"}
    };

    private final List<Sub> subs = new ArrayList<>();
    private final Environment environment;
    private final Logger logger;

    private Sub help;

    public BuiltinCommands(final List<Object> handlers, final Environment environment, final Logger logger) {
        this.environment = environment;
        this.logger = logger;

        for (final Object handler : handlers) {
            final List<Method> methods = new ArrayList<>();

            for (final Method method : handler.getClass().getDeclaredMethods()) {
                if (method.isAnnotationPresent(Subcommand.class) || method.isAnnotationPresent(HelpCommand.class)) {
                    methods.add(method);
                }
            }

            // Declared order is not guaranteed, so sort for a stable help page.
            methods.sort((a, b) -> a.getName().compareTo(b.getName()));

            for (final Method method : methods) {
                final Sub sub = new Sub(handler, method);

                if (method.isAnnotationPresent(HelpCommand.class)) this.help = sub;
                else this.subs.add(sub);
            }
        }

        this.subs.sort((a, b) -> a.name.compareTo(b.name));
    }

    public int size() {
        return this.subs.size();
    }

    public boolean execute(final CommandSender sender, final String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender);
            return true;
        }

        final Sub sub = find(args[0]);

        if (sub == null) {
            send(sender, "&cUnknown subcommand. Use &f/ahm help &cfor the list.");
            return true;
        }

        if (!allowed(sender, sub.permission)) {
            send(sender, "&cYou do not have permission to do that.");
            return true;
        }

        final Class<?>[] types = sub.method.getParameterTypes();
        final Object[] values = new Object[types.length];
        int next = 1;

        for (int i = 0; i < types.length; i++) {
            final Class<?> type = types[i];

            if (CommandSender.class.isAssignableFrom(type)) {
                values[i] = sender;
                continue;
            }

            final String raw = next < args.length ? args[next] : null;
            final Default fallback = defaultOf(sub.method, i);

            if (raw == null && fallback == null) {
                send(sender, "&cUsage: &f/ahm " + sub.name + " " + syntax(sub));
                return true;
            }

            final String text = raw != null ? raw : fallback.value();
            if (raw != null) next++;

            if (type == String.class) {
                values[i] = text;
            } else if (type == int.class || type == Integer.class) {
                try {
                    values[i] = Integer.parseInt(text);
                } catch (final NumberFormatException e) {
                    send(sender, "&c" + text + " is not a number.");
                    return true;
                }
            } else if (type == OnlinePlayer.class) {
                final Player player = this.environment.findPlayer(text);

                if (player == null) {
                    send(sender, "&cNo player called " + text + " is online.");
                    return true;
                }

                values[i] = wrap(player);

                if (values[i] == null) {
                    send(sender, "&cCould not run that command here.");
                    return true;
                }
            } else {
                send(sender, "&cThat command cannot run here.");
                return true;
            }
        }

        try {
            sub.method.setAccessible(true);
            sub.method.invoke(sub.handler, values);
        } catch (final InvocationTargetException | IllegalAccessException e) {
            send(sender, "&cAn error occurred. See the console.");
            this.logger.log(Level.WARNING, "Command /ahm " + sub.name + " failed", e.getCause() != null ? e.getCause() : e);
        }

        return true;
    }

    public List<String> tabComplete(final CommandSender sender, final String[] args) {
        if (args.length <= 1) {
            final List<String> names = new ArrayList<>();
            names.add("help");

            for (final Sub sub : this.subs) {
                if (allowed(sender, sub.permission)) names.add(sub.name);
            }

            return filter(names, args.length == 0 ? "" : args[0]);
        }

        final Sub sub = find(args[0]);
        if (sub == null || !allowed(sender, sub.permission)) return Collections.emptyList();

        // Position 1 of the arguments is the first value after the subcommand.
        final int position = args.length - 2;
        final List<String> tokens = tokens(sub);

        if (position >= tokens.size()) return Collections.emptyList();

        final String token = tokens.get(position);
        final List<String> options = token.equals("@players")
                ? this.environment.onlinePlayers()
                : this.environment.completion(token.replace("@", ""));

        return filter(options, args[args.length - 1]);
    }

    // The completions of a subcommand, one per value. Players are completed by default.
    private List<String> tokens(final Sub sub) {
        final List<String> tokens = new ArrayList<>();
        final CommandCompletion completion = sub.method.getAnnotation(CommandCompletion.class);

        if (completion != null) {
            Collections.addAll(tokens, completion.value().split(" "));
            return tokens;
        }

        for (final Class<?> type : sub.method.getParameterTypes()) {
            if (type == OnlinePlayer.class) tokens.add("@players");
            else if (!CommandSender.class.isAssignableFrom(type)) tokens.add("");
        }

        return tokens;
    }

    private void sendHelp(final CommandSender sender) {
        if (this.help != null && !allowed(sender, this.help.permission)) {
            send(sender, "&cYou do not have permission to do that.");
            return;
        }

        send(sender, LINE);
        send(sender, "&cAntiHaxerman &7commands:");

        for (final Sub sub : this.subs) {
            if (!allowed(sender, sub.permission)) continue;

            final String syntax = syntax(sub);

            send(sender, "&f/ahm " + sub.name + (syntax.isEmpty() ? "" : " &7" + syntax)
                    + " &8- &7" + sub.description);
        }

        send(sender, LINE);
    }

    private String syntax(final Sub sub) {
        for (final String[] entry : SYNTAX) {
            if (entry[0].equals(sub.name)) return entry[1];
        }

        final StringBuilder builder = new StringBuilder();
        final Class<?>[] types = sub.method.getParameterTypes();

        for (int i = 0; i < types.length; i++) {
            if (CommandSender.class.isAssignableFrom(types[i])) continue;

            final Name name = nameOf(sub.method, i);
            final String label = name != null ? name.value() : types[i] == OnlinePlayer.class ? "player" : "value";

            if (builder.length() > 0) builder.append(' ');
            builder.append(defaultOf(sub.method, i) != null ? "[" + label + "]" : "<" + label + ">");
        }

        return builder.toString();
    }

    private Sub find(final String name) {
        for (final Sub sub : this.subs) {
            if (sub.name.equalsIgnoreCase(name)) return sub;
        }

        return null;
    }

    private boolean allowed(final CommandSender sender, final String permission) {
        return permission.isEmpty() || sender.hasPermission(permission);
    }

    private void send(final CommandSender sender, final String message) {
        sender.sendMessage(ChatUtil.translate(message));
    }

    private List<String> filter(final List<String> options, final String typed) {
        final String prefix = typed.toLowerCase(Locale.ROOT);
        final List<String> matches = new ArrayList<>();

        for (final String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(prefix)) matches.add(option);
        }

        return matches;
    }

    private Object wrap(final Player player) {
        try {
            return OnlinePlayer.class.getConstructor(Player.class).newInstance(player);
        } catch (final ReflectiveOperationException e) {
            return null;
        }
    }

    private Default defaultOf(final Method method, final int index) {
        for (final java.lang.annotation.Annotation annotation : method.getParameterAnnotations()[index]) {
            if (annotation instanceof Default) return (Default) annotation;
        }

        return null;
    }

    private Name nameOf(final Method method, final int index) {
        for (final java.lang.annotation.Annotation annotation : method.getParameterAnnotations()[index]) {
            if (annotation instanceof Name) return (Name) annotation;
        }

        return null;
    }

    private static final class Sub {

        private final Object handler;
        private final Method method;
        private final String name, permission, description;

        private Sub(final Object handler, final Method method) {
            this.handler = handler;
            this.method = method;

            final Subcommand subcommand = method.getAnnotation(Subcommand.class);
            final CommandPermission permission = method.getAnnotation(CommandPermission.class);
            final Description description = method.getAnnotation(Description.class);

            this.name = subcommand != null ? subcommand.value() : "help";
            this.permission = permission != null ? permission.value() : "";
            this.description = description != null ? description.value() : "";
        }
    }
}
