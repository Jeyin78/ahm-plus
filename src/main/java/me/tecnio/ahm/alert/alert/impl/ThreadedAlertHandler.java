package me.tecnio.ahm.alert.alert.impl;

import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.alert.alert.AlertHandler;
import me.tecnio.ahm.config.ConfigManager;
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

            listeners.forEach(player -> player.getPlayer().spigot().sendMessage(alertMessage));
        });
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
