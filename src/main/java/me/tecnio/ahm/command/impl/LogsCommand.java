package me.tecnio.ahm.command.impl;

import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.CommandCompletion;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Description;
import co.aikar.commands.annotation.Subcommand;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.alert.LogManager;
import me.tecnio.ahm.command.AntiHaxermanCommand;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;

@CommandAlias("ahm")
public class LogsCommand extends AntiHaxermanCommand {

    private static final String LINE = "&7&m------------------------------";

    @Subcommand("logs")
    @CommandCompletion("@logplayers")
    @Description("Show the checks a player has flagged")
    @CommandPermission("ahm.logs")
    public void onLogs(final CommandSender sender, final String player) {
        AntiHaxerman.get(LogManager.class).read(player, entries ->
                // Back to the main thread to send the reply.
                Bukkit.getScheduler().runTask(AntiHaxerman.get().getPlugin(), () -> {
                    sendMessage(sender, LINE);
                    sendMessage(sender, "&c" + player + "&7's logs:");

                    if (entries.isEmpty()) sendMessage(sender, "&7Nothing logged.");

                    entries.forEach((check, count) -> sendMessage(sender, "&f" + check + " &7(x" + count + ")"));

                    sendMessage(sender, LINE);
                }));
    }

    @Subcommand("resetlogs")
    @Description("Delete every player's logs")
    @CommandPermission("ahm.resetlogs")
    public void onReset(final CommandSender sender) {
        AntiHaxerman.get(LogManager.class).reset(deleted ->
                Bukkit.getScheduler().runTask(AntiHaxerman.get().getPlugin(), () ->
                        sendMessage(sender, "&aDeleted " + deleted + " log files.")));
    }
}
