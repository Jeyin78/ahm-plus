package me.tecnio.ahm.listener.bukkit;

import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class BrandListener implements PluginMessageListener, Listener {

    public static final String CHANNEL = "MC|Brand";

    private final Map<UUID, String> brands = new ConcurrentHashMap<>();

    @Override
    public void onPluginMessageReceived(final String channel, final Player player, final byte[] message) {
        if (!CHANNEL.equals(channel) || message.length < 2) return;

        // The first byte is the string length.
        String brand = new String(message, 1, message.length - 1, StandardCharsets.UTF_8);

        // The client controls this text, so strip formatting and limit its length.
        brand = ChatColor.stripColor(brand).replaceAll("[\\p{Cntrl}&\u00a7]", "");
        if (brand.length() > 40) brand = brand.substring(0, 40);

        this.brands.put(player.getUniqueId(), brand);
    }

    @EventHandler
    public void onQuit(final PlayerQuitEvent event) {
        this.brands.remove(event.getPlayer().getUniqueId());
    }

    public String getBrand(final Player player) {
        return this.brands.getOrDefault(player.getUniqueId(), "Unknown");
    }
}
