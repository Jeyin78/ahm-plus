package me.tecnio.ahm.check.impl.speed;

import me.tecnio.ahm.util.Compat;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PositionCheck;
import me.tecnio.ahm.check.type.TeleportSensitive;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.data.tracker.impl.PositionTracker;
import me.tecnio.ahm.exempt.ExemptType;
import me.tecnio.ahm.update.PositionUpdate;
import org.bukkit.GameMode;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

@CheckManifest(name = "Speed", type = "F", description = "Detects very fast movement after a teleport.",
        threshold = 10)
public final class SpeedF extends Check implements PositionCheck, TeleportSensitive {

    public SpeedF(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final PositionUpdate update) {
        final PositionTracker position = data.getPositionTracker();
        final int ticks = position.getTicksSinceTeleport().getDelta();

        // The teleport's own jump is not movement, so it is skipped.
        if (!update.isPosition() || position.isTeleported() || ticks > 20) return;

        final GameMode mode = data.getPlayer().getGameMode();

        if (mode == GameMode.CREATIVE || Compat.isSpectator(mode)
                || data.getVelocityTracker().getTicksSinceVelocity() < 20
                || data.getVelocityTracker().getTicksSinceExplosion() < 20
                || this.isExempt(ExemptType.JOIN, ExemptType.FLIGHT, ExemptType.VEHICLE,
                        ExemptType.PISTON, ExemptType.CHUNK)) return;

        double max = AntiHaxerman.get(ConfigManager.class).getMaxTeleportSpeed();

        for (final PotionEffect effect : data.getPlayer().getActivePotionEffects()) {
            if (effect.getType().equals(PotionEffectType.SPEED)) max *= 1.0D + 0.2D * (effect.getAmplifier() + 1);
        }

        final double speed = position.getDeltaXZ();

        if (speed > max) {
            if (buffer.increase() > 1) {
                this.fail("Speed: %.3f Max: %.3f Ticks: %s", speed, max, ticks);
                buffer.reset();
            }
        } else {
            buffer.decreaseBy(0.05D);
        }
    }
}
