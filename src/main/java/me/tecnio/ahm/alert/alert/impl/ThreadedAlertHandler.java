package me.tecnio.ahm.alert.alert.impl;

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

            final TextComponent alertMessage = new TextComponent(fill(ChatUtil.translate(base), check, information));
            final String hover = fill(ChatUtil.translate(String.join("\n", config.getAlertHover())), check, information);

            if (!hover.isEmpty()) {
                alertMessage.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        new ComponentBuilder(hover).create()));
            }

            final String command = config.getAlertClickCommand();

            if (command != null && !command.isEmpty()) {
                alertMessage.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                        command.replace("%player%", data.getPlayer().getName())));
            }

            final Sound sound = parseSound(config.getAlertSound());

            listeners.forEach(listener -> {
                final Player player = listener.getPlayer();

                player.spigot().sendMessage(alertMessage);

                if (sound != null) player.playSound(player.getLocation(), sound, 1.0F, 1.0F);
            });
        });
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
