package me.tecnio.ahm.check.impl.noslow;

import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.data.PlayerData;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

@CheckManifest(name = "NoSlow", type = "B", description = "Detects using a bow while walking at normal speed.",
        threshold = 10)
public final class NoSlowB extends NoSlowCheck {

    public NoSlowB(final PlayerData data) {
        super(data);
    }

    @Override
    boolean startsUsing(final ItemStack item) {
        return item.getType() == Material.BOW
                && (isCreative() || data.getPlayer().getInventory().contains(Material.ARROW));
    }

    @Override
    int maxUseTicks() {
        return Integer.MAX_VALUE;
    }
}
