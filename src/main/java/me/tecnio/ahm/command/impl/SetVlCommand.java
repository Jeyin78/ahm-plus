package me.tecnio.ahm.command.impl;

import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.CommandCompletion;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Description;
import co.aikar.commands.annotation.Subcommand;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.api.CheckManager;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.command.AntiHaxermanCommand;
import me.tecnio.ahm.config.ConfigManager;
import org.bukkit.command.CommandSender;

@CommandAlias("ahm")
public class SetVlCommand extends AntiHaxermanCommand {

    @Subcommand("setvl")
    @CommandCompletion("@checks")
    @Description("Set the VL at which a check punishes")
    @CommandPermission("ahm.setvl")
    public void onCommand(final CommandSender sender, final String check, final int vl) {
        if (vl < 1) {
            sendMessage(sender, "&cThe VL must be at least 1.");
            return;
        }

        for (final Class<?> type : AntiHaxerman.get(CheckManager.class).getChecks()) {
            final CheckManifest info = type.getAnnotation(CheckManifest.class);

            if (!(info.name() + info.type()).equalsIgnoreCase(check)) continue;

            final ConfigManager config = AntiHaxerman.get(ConfigManager.class);
            final String id = info.name() + "." + info.type();
            final int old = config.getMaxVl(id);

            config.setMaxVl(id, vl);
            sendMessage(sender, "&c" + info.name() + info.type() + " &7max VL: &f" + old + " &7-> &a" + vl);
            return;
        }

        sendMessage(sender, "&cNo check called " + check + ". Names look like SpeedC.");
    }
}
