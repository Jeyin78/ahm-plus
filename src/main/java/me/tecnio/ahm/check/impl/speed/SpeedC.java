package me.tecnio.ahm.check.impl.speed;

import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PositionCheck;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.data.tracker.impl.VelocityTracker;
import me.tecnio.ahm.exempt.ExemptType;
import me.tecnio.ahm.update.PositionUpdate;
import me.tecnio.ahm.util.math.MathUtil;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

@CheckManifest(name = "Speed", type = "C", description = "Limits horizontal speed.", threshold = 10)
public final class SpeedC extends Check implements PositionCheck {

    public SpeedC(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final PositionUpdate update) {
        if (!update.isPosition()) return;

        if (this.isExempt(ExemptType.JOIN, ExemptType.TELEPORT, ExemptType.TELEPORTED_RECENTLY,
                ExemptType.FLIGHT, ExemptType.VEHICLE, ExemptType.PISTON, ExemptType.CHUNK)) return;

        double max = AntiHaxerman.get(ConfigManager.class).getMaxHorizontalSpeed();

        // Speed potions raise the limit by 20% per level.
        for (final PotionEffect effect : data.getPlayer().getActivePotionEffects()) {
            if (effect.getType().equals(PotionEffectType.SPEED)) max *= 1.0D + 0.2D * (effect.getAmplifier() + 1);
        }

        // Knockback and explosions raise it for a short time.
        final VelocityTracker velocity = data.getVelocityTracker();

        if (velocity.getTicksSinceVelocity() < 20) {
            max += MathUtil.hypot(velocity.getVelocity().getX(), velocity.getVelocity().getZ());
        }

        if (velocity.getTicksSinceExplosion() < 20) {
            max += MathUtil.hypot(velocity.getExplosion().getX(), velocity.getExplosion().getZ());
        }

        final double speed = data.getPositionTracker().getDeltaXZ();

        if (speed > max) {
            this.fail("Speed: %.3f Max: %.3f", speed, max);
        }
    }
}
