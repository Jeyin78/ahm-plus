package me.tecnio.ahm.command.impl;

import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Description;
import co.aikar.commands.annotation.Subcommand;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.command.AntiHaxermanCommand;
import me.tecnio.ahm.gui.ChecksGui;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@CommandAlias("ahm")
public class GuiCommand extends AntiHaxermanCommand {

    @Subcommand("gui")
    @Description("Toggle checks on or off")
    @CommandPermission(ChecksGui.PERMISSION)
    public void onCommand(final CommandSender sender) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("This command can only be executed by players.");
            return;
        }

        AntiHaxerman.get(ChecksGui.class).open((Player) sender);
    }
}
