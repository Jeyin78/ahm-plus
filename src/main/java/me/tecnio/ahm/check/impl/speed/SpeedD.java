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
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

// Upward only: normal falling reaches far higher speeds.
@CheckManifest(name = "Speed", type = "D", description = "Limits upward speed.", threshold = 10)
public final class SpeedD extends Check implements PositionCheck {

    private int ticksSinceSlime = 100;

    public SpeedD(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final PositionUpdate update) {
        // Slime bounces keep launching the player after they leave the block.
        if (this.isExempt(ExemptType.SLIME)) this.ticksSinceSlime = 0;
        else ++this.ticksSinceSlime;

        if (!update.isPosition() || this.ticksSinceSlime < 40) return;

        if (this.isExempt(ExemptType.JOIN, ExemptType.TELEPORT, ExemptType.TELEPORTED_RECENTLY,
                ExemptType.FLIGHT, ExemptType.VEHICLE, ExemptType.PISTON, ExemptType.CHUNK)) return;

        double max = AntiHaxerman.get(ConfigManager.class).getMaxVerticalSpeed();

        for (final PotionEffect effect : data.getPlayer().getActivePotionEffects()) {
            if (effect.getType().equals(PotionEffectType.JUMP)) max += 0.1D * (effect.getAmplifier() + 1);
        }

        final VelocityTracker velocity = data.getVelocityTracker();

        if (velocity.getTicksSinceVelocity() < 20) {
            max += Math.max(0.0D, velocity.getVelocity().getY());
        }

        if (velocity.getTicksSinceExplosion() < 20) {
            max += Math.max(0.0D, velocity.getExplosion().getY());
        }

        final double speed = data.getPositionTracker().getDeltaY();

        // Stepping up can be exactly 0.6, so allow for rounding.
        if (speed > max + 1.0E-4) {
            this.fail("Speed: %.3f Max: %.3f", speed, max);
        }
    }
}
