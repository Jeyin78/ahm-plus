package me.tecnio.ahm.check.impl.interact;

import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.data.PlayerData;
import org.bukkit.Location;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

@CheckManifest(name = "Interact", type = "F", description = "Limits horizontal speed in water.",
        threshold = 10)
public final class InteractF extends WaterCheck {

    public InteractF(final PlayerData data) {
        super(data);
    }

    @Override
    int graceTicks() {
        return AntiHaxerman.get(ConfigManager.class).getWaterGraceF();
    }

    @Override
    void checkSpeed(final Location location) {
        double max = AntiHaxerman.get(ConfigManager.class).getMaxWaterHorizontal();

        // Depth Strider lets players move much faster in water.
        final ItemStack boots = data.getPlayer().getInventory().getBoots();
        if (boots != null) max += 0.06D * Math.min(3, boots.getEnchantmentLevel(Enchantment.DEPTH_STRIDER));

        for (final PotionEffect effect : data.getPlayer().getActivePotionEffects()) {
            if (effect.getType().equals(PotionEffectType.SPEED)) max *= 1.0D + 0.2D * (effect.getAmplifier() + 1);
        }

        final double speed = data.getPositionTracker().getDeltaXZ();

        if (speed > max) {
            if (buffer.increase() > AntiHaxerman.get(ConfigManager.class).getWaterBufferF()) {
                this.fail("Speed: %.3f Max: %.3f", speed, max);
                buffer.reset();
            }
        } else {
            buffer.decreaseBy(0.5D);
        }
    }
}
