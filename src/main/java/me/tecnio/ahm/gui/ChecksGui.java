package me.tecnio.ahm.gui;

import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.api.CheckManager;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.util.string.ChatUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class ChecksGui implements InventoryHolder, Listener {

    public static final String PERMISSION = "ahm.gui";

    private Inventory inventory;

    public void open(final Player player) {
        if (this.inventory == null) {
            final int size = (checks().size() + 8) / 9 * 9;
            this.inventory = Bukkit.createInventory(this, size, ChatUtil.translate("&4AntiHaxerman Checks"));
        }

        for (int slot = 0; slot < checks().size(); slot++) {
            render(slot);
        }

        player.openInventory(this.inventory);
    }

    public void closeAll() {
        if (this.inventory == null) return;

        for (final HumanEntity viewer : new ArrayList<>(this.inventory.getViewers())) {
            viewer.closeInventory();
        }
    }

    @Override
    public Inventory getInventory() {
        return this.inventory;
    }

    @EventHandler
    public void onClick(final InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder() != this) return;

        // Cancel everything so items cannot be moved in or out.
        event.setCancelled(true);

        final int slot = event.getRawSlot();

        if (slot < 0 || slot >= checks().size()) return;
        if (!event.getWhoClicked().hasPermission(PERMISSION)) return;
        if (!event.isLeftClick() && !event.isRightClick()) return;

        final ConfigManager config = AntiHaxerman.get(ConfigManager.class);
        final String id = id(slot);

        config.setEnabled(id, !config.isEnabled(id));
        render(slot);
    }

    @EventHandler
    public void onDrag(final InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() == this) event.setCancelled(true);
    }

    private void render(final int slot) {
        final CheckManifest info = checks().get(slot).getAnnotation(CheckManifest.class);
        final boolean enabled = AntiHaxerman.get(ConfigManager.class).isEnabled(id(slot));

        // 1.8 wool data: 5 = lime, 14 = red
        final ItemStack item = new ItemStack(Material.WOOL, 1, (short) (enabled ? 5 : 14));
        final ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(ChatUtil.translate((enabled ? "&a" : "&c") + info.name() + " (" + info.type() + ")"));

        final List<String> lore = Arrays.asList(
                ChatUtil.translate("&7" + info.description()),
                ChatUtil.translate(enabled ? "&aEnabled" : "&cDisabled"),
                ChatUtil.translate("&8Click to toggle")
        );

        meta.setLore(lore);
        item.setItemMeta(meta);

        this.inventory.setItem(slot, item);
    }

    private String id(final int slot) {
        final CheckManifest info = checks().get(slot).getAnnotation(CheckManifest.class);

        return info.name() + "." + info.type();
    }

    private List<Class<?>> checks() {
        return AntiHaxerman.get(CheckManager.class).getChecks();
    }
}
