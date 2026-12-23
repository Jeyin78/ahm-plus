package me.tecnio.ahm.util;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;

/**
 * Things the 1.8 API has that 1.7.10 does not, or that differ between them. Anything 1.8 only
 * is looked up by name so that the plugin loads on both.
 */
public final class Compat {

    private static final Method ONLINE_PLAYERS;
    private static final Method ADD_ITEM_FLAGS;
    private static final Object HIDE_ATTRIBUTES;
    private static final Enchantment DEPTH_STRIDER = Enchantment.getByName("DEPTH_STRIDER");

    static {
        Method online = null;

        try {
            online = Bukkit.class.getMethod("getOnlinePlayers");
        } catch (final ReflectiveOperationException ignored) {
        }

        ONLINE_PLAYERS = online;

        Method flags = null;
        Object hide = null;

        try {
            final Class<?> flag = Class.forName("org.bukkit.inventory.ItemFlag");

            // addItemFlags takes an array of flags.
            flags = ItemMeta.class.getMethod("addItemFlags", java.lang.reflect.Array.newInstance(flag, 0).getClass());
            hide = flag.getMethod("valueOf", String.class).invoke(null, "HIDE_ATTRIBUTES");
        } catch (final ReflectiveOperationException | LinkageError ignored) {
            // Item flags do not exist on 1.7.10.
        }

        ADD_ITEM_FLAGS = flags;
        HIDE_ATTRIBUTES = hide;
    }

    private Compat() {
    }

    // Spectator mode does not exist on 1.7.10.
    public static boolean isSpectator(final GameMode mode) {
        return mode != null && mode.name().equals("SPECTATOR");
    }

    // Slime blocks do not exist on 1.7.10.
    public static boolean isSlimeBlock(final Material material) {
        return material != null && material.name().equals("SLIME_BLOCK");
    }

    // Depth Strider does not exist on 1.7.10.
    public static int depthStrider(final ItemStack item) {
        return item == null || DEPTH_STRIDER == null ? 0 : item.getEnchantmentLevel(DEPTH_STRIDER);
    }

    // The online players come back as an array on some versions and a collection on others.
    @SuppressWarnings("unchecked")
    public static Collection<Player> onlinePlayers() {
        try {
            final Object result = ONLINE_PLAYERS.invoke(null);

            if (result instanceof Player[]) return new ArrayList<>(Arrays.asList((Player[]) result));

            return new ArrayList<>((Collection<Player>) result);
        } catch (final ReflectiveOperationException | RuntimeException e) {
            return Collections.emptyList();
        }
    }

    /** Sends a clickable message, or the plain text if the server cannot. */
    public static void send(final Player player, final Object component, final String plain) {
        try {
            if (component == null) throw new IllegalStateException();

            me.tecnio.ahm.util.string.ComponentSender.send(player, component);
        } catch (final Throwable e) {
            player.sendMessage(plain);
        }
    }

    public static void hideAttributes(final ItemMeta meta) {
        if (ADD_ITEM_FLAGS == null) return;

        try {
            final Object flags = java.lang.reflect.Array.newInstance(HIDE_ATTRIBUTES.getClass(), 1);
            java.lang.reflect.Array.set(flags, 0, HIDE_ATTRIBUTES);

            ADD_ITEM_FLAGS.invoke(meta, flags);
        } catch (final ReflectiveOperationException | RuntimeException ignored) {
        }
    }
}
