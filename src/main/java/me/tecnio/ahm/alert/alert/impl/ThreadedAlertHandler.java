package me.tecnio.ahm.alert.alert.impl;

import me.tecnio.ahm.util.Compat;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.alert.alert.AlertHandler;
import me.tecnio.ahm.config.ConfigManager;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import java.util.Locale;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.enums.CheckState;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.util.string.ChatUtil;
import net.md_5.bungee.api.chat.*;

import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

public class ThreadedAlertHandler implements AlertHandler {

    private final Executor executor = Executors.newSingleThreadExecutor();

    @Override
    public void handle(final Set<PlayerData> listeners, final String base, final Check check, final String information) {
        this.executor.execute(() -> {
            final PlayerData data = check.getData();

            final ConfigManager config = AntiHaxerman.get(ConfigManager.class);

            final String plain = fill(ChatUtil.translate(base), check, information);
            final String hover = fill(ChatUtil.translate(String.join("\n", config.getAlertHover())), check, information);
            final String command = config.getAlertClickCommand();

            final Object alertMessage = build(plain, hover, command, data.getPlayer().getName());

            final Sound sound = parseSound(config.getAlertSound());

            listeners.forEach(listener -> {
                final Player player = listener.getPlayer();

                Compat.send(player, alertMessage, plain);

                if (sound != null) player.playSound(player.getLocation(), sound, 1.0F, 1.0F);
            });
        });
    }

    // Null if the chat components are not available, which makes the plain text go out instead.
    private Object build(final String text, final String hover, final String command, final String name) {
        try {
            final TextComponent message = new TextComponent(text);

            if (!hover.isEmpty()) {
                message.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new ComponentBuilder(hover).create()));
            }

            if (command != null && !command.isEmpty()) {
                message.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command.replace("%player%", name)));
            }

            return message;
        } catch (final Throwable e) {
            return null;
        }
    }

    private Sound parseSound(final String name) {
        if (name == null || name.isEmpty()) return null;

        try {
            return Sound.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }

    private String fill(final String template, final Check check, final String information) {
        final PlayerData data = check.getData();

        return template
                .replace("%player%", data.getPlayer().getName())
                .replace("%check%", check.getName())
                .replace("%type%", check.getType())
                .replace("%vl%", Integer.toString(check.getViolations()))
                .replace("%maxvl%", Integer.toString(check.getMaxVl()))
                .replace("%ping%", Integer.toString(data.getConnectionTracker().getTransactionPing()))
                .replace("%state%", ChatUtil.translate(check.getState().getDisplayName()))
                .replace("%dev%", check.getState() != CheckState.STABLE ? ChatUtil.translate("&7*") : "")
                .replace("%description%", check.getDescription())
                .replace("%debug%", information);
    }
}
