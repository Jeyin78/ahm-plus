package me.tecnio.ahm.util.string;

import net.md_5.bungee.api.chat.BaseComponent;
import org.bukkit.entity.Player;

/**
 * Kept apart so that a server without the chat API only fails inside this class.
 */
public final class ComponentSender {

    private ComponentSender() {
    }

    public static void send(final Player player, final Object component) {
        player.spigot().sendMessage((BaseComponent) component);
    }
}
