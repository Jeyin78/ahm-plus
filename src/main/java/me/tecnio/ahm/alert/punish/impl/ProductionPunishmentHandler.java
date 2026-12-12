package me.tecnio.ahm.alert.punish.impl;

import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.alert.punish.PunishmentHandler;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.util.string.ChatUtil;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;

public class ProductionPunishmentHandler implements PunishmentHandler {

    // Matches ban, tempban, ban-ip and plugin:ban, but not unban.
    private static final Pattern BAN_COMMAND =
            Pattern.compile("^/?(?:\\w+:)?(?:temp-?)?ban(?:-?ip)?(?:\\s|$)", Pattern.CASE_INSENSITIVE);

    @Override
    public void punish(final Check check) {
        if (!check.isPunishing()) return;

        // Repeat flags run the commands again, so only announce the ban once.
        if (check.getPunishments().stream().anyMatch(command -> BAN_COMMAND.matcher(command).find())
                && check.getData().getBanAnnounced().compareAndSet(false, true)) {
            this.broadcast(check);
        }

        check.getPunishments().forEach(s -> {
            this.execute(s.replace("%player%", check.getData().getPlayer().getName()));;
        });
    }

    private void broadcast(final Check check) {
        final String template = AntiHaxerman.get(ConfigManager.class).getBanBroadcast();

        if (template == null || template.isEmpty()) return;

        final String message = ChatUtil.translate(template)
                .replace("%player%", check.getData().getPlayer().getName())
                .replace("%check%", check.getName())
                .replace("%type%", check.getType());

        Bukkit.getScheduler().runTask(AntiHaxerman.get().getPlugin(), () -> Bukkit.broadcastMessage(message));
    }

    private void execute(final String command) {
        Bukkit.getScheduler().runTask(AntiHaxerman.get().getPlugin(),
                () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command));
    }
}
