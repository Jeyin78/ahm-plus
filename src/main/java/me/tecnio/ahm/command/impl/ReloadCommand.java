package me.tecnio.ahm.command.impl;

import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Description;
import co.aikar.commands.annotation.Subcommand;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.command.AntiHaxermanCommand;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;

import java.io.IOException;

@CommandAlias("ahm")
public class ReloadCommand extends AntiHaxermanCommand {

    @Subcommand("reload")
    @Description("Reload the config")
    @CommandPermission("ahm.reload")
    public void onCommand(final CommandSender sender) {
        try {
            AntiHaxerman.get().reload();
            sendMessage(sender, "&aAntiHaxerman config reloaded.");
        } catch (final IOException | InvalidConfigurationException e) {
            sendMessage(sender, "&cCould not reload, config.yml is invalid. See the console.");
            AntiHaxerman.get().getPlugin().getLogger().warning("config.yml is invalid: " + e.getMessage());
        }
    }
}
