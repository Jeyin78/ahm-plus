package me.tecnio.ahm.check.impl.noslow;

import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.data.PlayerData;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

@CheckManifest(name = "NoSlow", type = "A", description = "Detects eating or drinking while walking at normal speed.",
        threshold = 10)
public final class NoSlowA extends NoSlowCheck {

    public NoSlowA(final PlayerData data) {
        super(data);
    }

    @Override
    boolean startsUsing(final ItemStack item) {
        if (isCreative()) return false;

        // Milk and drinkable potions slow the player too. Bit 0x4000 marks a splash potion.
        if (item.getType() == Material.MILK_BUCKET) return true;
        if (item.getType() == Material.POTION) return (item.getDurability() & 0x4000) == 0;
        if (!item.getType().isEdible()) return false;

        // A full player can only eat golden apples.
        return item.getType() == Material.GOLDEN_APPLE || data.getPlayer().getFoodLevel() < 20;
    }

    @Override
    boolean exemptsDrop() {
        return AntiHaxerman.get(ConfigManager.class).isNoSlowExemptDrop();
    }

    @Override
    int maxUseTicks() {
        return 32;
    }
}
