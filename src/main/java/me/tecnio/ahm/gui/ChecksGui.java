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
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A main menu with one item per check category, each opening a page with its checks.
 */
public final class ChecksGui implements Listener {

    public static final String PERMISSION = "ahm.gui";

    // Menus are shared, so every viewer sees changes immediately.
    private Menu mainMenu;
    private final Map<String, Menu> categoryMenus = new LinkedHashMap<>();

    public void open(final Player player) {
        if (this.mainMenu == null) build();

        renderMain();
        this.categoryMenus.values().forEach(this::renderCategory);

        player.openInventory(this.mainMenu.inventory);
    }

    public void closeAll() {
        if (this.mainMenu == null) return;

        close(this.mainMenu);
        this.categoryMenus.values().forEach(this::close);
    }

    private void close(final Menu menu) {
        for (final HumanEntity viewer : new ArrayList<>(menu.inventory.getViewers())) {
            viewer.closeInventory();
        }
    }

    private void build() {
        final Map<String, List<CheckManifest>> categories = new LinkedHashMap<>();

        for (final Class<?> check : AntiHaxerman.get(CheckManager.class).getChecks()) {
            final CheckManifest info = check.getAnnotation(CheckManifest.class);

            categories.computeIfAbsent(info.name(), name -> new ArrayList<>()).add(info);
        }

        this.mainMenu = new Menu(null, new ArrayList<>(), size(categories.size()), "&4AntiHaxerman Checks");

        categories.forEach((name, checks) ->
                // One spare row for the back button.
                this.categoryMenus.put(name, new Menu(name, checks, size(checks.size()) + 9, "&4" + name + " Checks")));
    }

    private int size(final int items) {
        return (items + 8) / 9 * 9;
    }

    @EventHandler
    public void onClick(final InventoryClickEvent event) {
        final InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (!(holder instanceof Menu)) return;

        // Cancel everything so items cannot be moved in or out.
        event.setCancelled(true);

        final Menu menu = (Menu) holder;
        final int slot = event.getRawSlot();

        if (slot < 0 || slot >= menu.inventory.getSize()) return;
        if (!event.getWhoClicked().hasPermission(PERMISSION)) return;
        if (!event.isLeftClick() && !event.isRightClick()) return;

        if (menu == this.mainMenu) {
            final List<Menu> pages = new ArrayList<>(this.categoryMenus.values());

            if (slot < pages.size()) switchTo(event.getWhoClicked(), pages.get(slot));
        } else if (slot == menu.inventory.getSize() - 5) {
            renderMain();
            switchTo(event.getWhoClicked(), this.mainMenu);
        } else if (slot < menu.checks.size()) {
            final ConfigManager config = AntiHaxerman.get(ConfigManager.class);
            final String id = id(menu.checks.get(slot));

            config.setEnabled(id, !config.isEnabled(id));
            renderCategory(menu);
        }
    }

    @EventHandler
    public void onDrag(final InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Menu) event.setCancelled(true);
    }

    // Inventories must not be swapped while the click event is still being handled.
    private void switchTo(final HumanEntity viewer, final Menu menu) {
        Bukkit.getScheduler().runTask(AntiHaxerman.get().getPlugin(), () -> {
            viewer.openInventory(menu.inventory);
        });
    }

    private void renderMain() {
        int slot = 0;

        for (final Menu page : this.categoryMenus.values()) {
            final long enabled = page.checks.stream()
                    .filter(info -> AntiHaxerman.get(ConfigManager.class).isEnabled(id(info)))
                    .count();

            this.mainMenu.inventory.setItem(slot++, item(icon(page.category), 0, "&c" + page.category,
                    "&7" + enabled + "/" + page.checks.size() + " enabled",
                    "&8Click to view"));
        }
    }

    private void renderCategory(final Menu menu) {
        for (int slot = 0; slot < menu.checks.size(); slot++) {
            final CheckManifest info = menu.checks.get(slot);
            final boolean enabled = AntiHaxerman.get(ConfigManager.class).isEnabled(id(info));

            // 1.8 wool data: 5 = lime, 14 = red
            menu.inventory.setItem(slot, item(Material.WOOL, enabled ? 5 : 14,
                    (enabled ? "&a" : "&c") + info.name() + " (" + info.type() + ")",
                    "&7" + info.description(),
                    enabled ? "&aEnabled" : "&cDisabled",
                    "&8Click to toggle"));
        }

        menu.inventory.setItem(menu.inventory.getSize() - 5, item(Material.ARROW, 0, "&eBack"));
    }

    private Material icon(final String category) {
        switch (category) {
            case "Aim": return Material.BOW;
            case "Aura": return Material.DIAMOND_SWORD;
            case "AutoClicker": return Material.STONE_BUTTON;
            case "BedAura": return Material.BED;
            case "FastBreak": return Material.DIAMOND_PICKAXE;
            case "Flight": return Material.FEATHER;
            case "GroundSpoof": return Material.DIAMOND_BOOTS;
            case "Hitbox": return Material.ARMOR_STAND;
            case "Interact": return Material.CHEST;
            case "Protocol": return Material.PAPER;
            case "Scaffold": return Material.BRICK;
            case "Speed": return Material.SUGAR;
            case "Timer": return Material.WATCH;
            case "Velocity": return Material.SLIME_BALL;
            default: return Material.BOOK;
        }
    }

    private ItemStack item(final Material material, final int data, final String name, final String... lore) {
        final ItemStack item = new ItemStack(material, 1, (short) data);
        final ItemMeta meta = item.getItemMeta();

        final List<String> lines = new ArrayList<>(Arrays.asList(lore));
        lines.replaceAll(ChatUtil::translate);

        meta.setDisplayName(ChatUtil.translate(name));
        meta.setLore(lines);
        // Hides damage values on weapons and armor.
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);

        return item;
    }

    private String id(final CheckManifest info) {
        return info.name() + "." + info.type();
    }

    private static final class Menu implements InventoryHolder {

        private final String category;
        private final List<CheckManifest> checks;
        private final Inventory inventory;

        private Menu(final String category, final List<CheckManifest> checks, final int size, final String title) {
            this.category = category;
            this.checks = checks;
            this.inventory = Bukkit.createInventory(this, size, ChatUtil.translate(title));
        }

        @Override
        public Inventory getInventory() {
            return this.inventory;
        }
    }
}
