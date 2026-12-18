package me.tecnio.ahm.command.impl;

import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.CommandCompletion;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Default;
import co.aikar.commands.annotation.Description;
import co.aikar.commands.annotation.Subcommand;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.alert.LogManager;
import me.tecnio.ahm.command.AntiHaxermanCommand;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@CommandAlias("ahm")
public class LogsCommand extends AntiHaxermanCommand {

    private static final int PER_PAGE = 4;
    private static final String LINE = "&7&m------------------------------";

    @Subcommand("logs")
    @CommandCompletion("@logplayers")
    @Description("Show the checks a player has flagged")
    @CommandPermission("ahm.logs")
    public void onLogs(final CommandSender sender, final String player, @Default("1") final int page) {
        AntiHaxerman.get(LogManager.class).read(player, log ->
                // Back to the main thread to send the reply.
                Bukkit.getScheduler().runTask(AntiHaxerman.get().getPlugin(), () -> {
                    // Newest first, so page 1 holds the latest checks.
                    final List<Map.Entry<String, Integer>> entries = new ArrayList<>(log.entries.entrySet());
                    Collections.reverse(entries);

                    final int pages = Math.max(1, (entries.size() + PER_PAGE - 1) / PER_PAGE);
                    final int shown = Math.min(Math.max(page, 1), pages);
                    final List<Map.Entry<String, Integer>> slice = new ArrayList<>(entries.subList(
                            (shown - 1) * PER_PAGE, Math.min(entries.size(), shown * PER_PAGE)));

                    // Within a page the latest check is at the bottom.
                    Collections.reverse(slice);

                    sendMessage(sender, LINE);
                    sendMessage(sender, "&c" + player + "&7's logs &8(&c" + log.punishments + " punishment"
                            + (log.punishments == 1 ? "" : "s") + "&8):");

                    if (entries.isEmpty()) sendMessage(sender, "&7Nothing logged.");

                    slice.forEach(entry -> sendMessage(sender, "&f" + entry.getKey() + " &7(x" + entry.getValue() + ")"));

                    sendMessage(sender, "&7Page " + shown + "/" + pages + " &8- &7/ahm logs " + player + " <page>");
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
