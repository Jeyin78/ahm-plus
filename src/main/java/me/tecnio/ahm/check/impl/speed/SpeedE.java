package me.tecnio.ahm.check.impl.speed;

import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PositionCheck;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.exempt.ExemptType;
import me.tecnio.ahm.update.PositionUpdate;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

@CheckManifest(name = "Speed", type = "E", description = "Detects YPort: fast movement with little height change.",
        threshold = 10, maxBuffer = 8)
public final class SpeedE extends Check implements PositionCheck {

    public SpeedE(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final PositionUpdate update) {
        if (!update.isPosition()) return;

        // Ice, low ceilings, knockback and the like all cause legitimate fast, flat movement.
        if (this.isExempt(ExemptType.JOIN, ExemptType.TELEPORT, ExemptType.TELEPORTED_RECENTLY,
                ExemptType.FLIGHT, ExemptType.VEHICLE, ExemptType.PISTON, ExemptType.CHUNK,
                ExemptType.ICE, ExemptType.SLIME, ExemptType.UNDER_BLOCK)
                || data.getVelocityTracker().getTicksSinceVelocity() < 20
                || data.getVelocityTracker().getTicksSinceExplosion() < 20) {
            buffer.reset();
            return;
        }

        final ConfigManager config = AntiHaxerman.get(ConfigManager.class);
        double max = config.getYPortMaxHorizontal();

        for (final PotionEffect effect : data.getPlayer().getActivePotionEffects()) {
            if (effect.getType().equals(PotionEffectType.SPEED)) max *= 1.0D + 0.2D * (effect.getAmplifier() + 1);
        }

        final double horizontal = data.getPositionTracker().getDeltaXZ();
        final double vertical = Math.abs(data.getPositionTracker().getDeltaY());

        if (horizontal > max && vertical < config.getYPortMaxVertical()) {
            if (buffer.increase() > 3) {
                this.fail("Horizontal: %.3f Vertical: %.3f", horizontal, vertical);
            }
        } else {
            buffer.decreaseBy(0.25D);
        }
    }
}
