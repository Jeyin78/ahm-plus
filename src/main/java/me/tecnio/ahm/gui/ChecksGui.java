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
import org.bukkit.event.inventory.ClickType;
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

    // Six rows: a glass border around a 7 by 4 area for items.
    private static final int SIZE = 54, ITEMS_PER_ROW = 7, BACK_SLOT = 49;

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

            // Hitbox checks are shown as reach checks, under their own config names.
            final String category = info.name().equals("Hitbox") ? "Reach" : info.name();

            categories.computeIfAbsent(category, name -> new ArrayList<>()).add(info);
        }

        this.mainMenu = new Menu(null, new ArrayList<>(), SIZE, "&4AntiHaxerman Checks");

        categories.forEach((name, checks) ->
                this.categoryMenus.put(name, new Menu(name, checks, SIZE, "&4" + name + " Checks")));

        border(this.mainMenu);
        this.categoryMenus.values().forEach(this::border);
    }

    private void border(final Menu menu) {
        // 1.8 glass pane data 7 = gray
        final ItemStack pane = item(Material.STAINED_GLASS_PANE, 7, " ");

        for (int slot = 0; slot < SIZE; slot++) {
            final int row = slot / 9, column = slot % 9;

            if (row == 0 || row == 5 || column == 0 || column == 8) menu.inventory.setItem(slot, pane);
        }
    }

    // Position of the nth item inside the border.
    private int slotOf(final int index) {
        return 9 * (1 + index / ITEMS_PER_ROW) + 1 + index % ITEMS_PER_ROW;
    }

    // The reverse of slotOf, or -1 for border slots.
    private int indexOf(final int slot) {
        final int row = slot / 9, column = slot % 9;

        if (row < 1 || row > 4 || column < 1 || column > ITEMS_PER_ROW) return -1;

        return (row - 1) * ITEMS_PER_ROW + column - 1;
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

        final ClickType click = event.getClick();

        // Middle click only exists in creative mode, so dropping (Q) does the same.
        if (click != ClickType.LEFT && click != ClickType.SHIFT_LEFT && click != ClickType.RIGHT
                && click != ClickType.SHIFT_RIGHT && click != ClickType.MIDDLE && click != ClickType.DROP
                && click != ClickType.CONTROL_DROP) return;

        final int index = indexOf(slot);

        if (menu == this.mainMenu) {
            final List<Menu> pages = new ArrayList<>(this.categoryMenus.values());

            if (index >= 0 && index < pages.size()) switchTo(event.getWhoClicked(), pages.get(index));
        } else if (slot == BACK_SLOT) {
            renderMain();
            switchTo(event.getWhoClicked(), this.mainMenu);
        } else if (index >= 0 && index < menu.checks.size()) {
            final ConfigManager config = AntiHaxerman.get(ConfigManager.class);
            final String id = id(menu.checks.get(index));

            switch (click) {
                case RIGHT:
                    config.setMaxVl(id, config.getMaxVl(id) + 1);
                    break;

                case SHIFT_RIGHT:
                    config.setMaxVl(id, Math.max(1, config.getMaxVl(id) - 1));
                    break;

                case SHIFT_LEFT:
                    config.setSetback(id, !config.getSetbackMap().get(id));
                    break;

                case MIDDLE:
                case DROP:
                case CONTROL_DROP:
                    config.setPunishing(id, !config.getPunishMap().get(id));
                    break;

                default:
                    config.setEnabled(id, !config.isEnabled(id));
                    break;
            }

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
        int index = 0;

        for (final Menu page : this.categoryMenus.values()) {
            final long enabled = page.checks.stream()
                    .filter(info -> AntiHaxerman.get(ConfigManager.class).isEnabled(id(info)))
                    .count();

            this.mainMenu.inventory.setItem(slotOf(index++), item(icon(page.category), 0, "&c" + page.category,
                    "&7" + enabled + "/" + page.checks.size() + " enabled",
                    "&8Click to view"));
        }
    }

    private void renderCategory(final Menu menu) {
        for (int index = 0; index < menu.checks.size(); index++) {
            final CheckManifest info = menu.checks.get(index);
            final boolean enabled = AntiHaxerman.get(ConfigManager.class).isEnabled(id(info));

            // 1.8 wool data: 5 = lime, 14 = red
            menu.inventory.setItem(slotOf(index), item(Material.WOOL, enabled ? 5 : 14,
                    (enabled ? "&a" : "&c") + info.name() + " (" + info.type() + ")",
                    "&7" + info.description(),
                    enabled ? "&aEnabled" : "&cDisabled",
                    "&7Max VL: &f" + AntiHaxerman.get(ConfigManager.class).getMaxVl(id(info)),
                    "&7Punish: " + state(AntiHaxerman.get(ConfigManager.class).getPunishMap().get(id(info)))
                            + "  &7Setback: " + state(AntiHaxerman.get(ConfigManager.class).getSetbackMap().get(id(info))),
                    "&8Left click: toggle check",
                    "&8Shift left click: toggle setback",
                    "&8Middle click or Q: toggle punish",
                    "&8Right click: +1 max VL",
                    "&8Shift right click: -1 max VL"));
        }

        menu.inventory.setItem(BACK_SLOT, item(Material.ARROW, 0, "&eBack"));
    }

    private String state(final Boolean value) {
        return value != null && value ? "&aon" : "&coff";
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
            case "Reach": return Material.FISHING_ROD;
            case "Interact": return Material.CHEST;
            case "NoSlow": return Material.SOUL_SAND;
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
