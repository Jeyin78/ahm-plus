package me.tecnio.ahm.check.impl.flight;

import me.tecnio.ahm.util.Compat;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PositionCheck;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.data.tracker.impl.PositionTracker;
import me.tecnio.ahm.exempt.ExemptType;
import me.tecnio.ahm.update.PositionUpdate;
import org.bukkit.GameMode;
import org.bukkit.potion.PotionEffectType;

@CheckManifest(name = "Flight", type = "E", description = "Detects jumping higher than possible (HighJump).",
        threshold = 10)
public final class FlightE extends Check implements PositionCheck {

    private double groundY = Double.NaN;
    private int ticksSinceSlime = 100;

    public FlightE(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final PositionUpdate update) {
        if (!update.isPosition()) return;

        final PositionTracker position = data.getPositionTracker();
        final double y = position.getY();

        if (this.isExempt(ExemptType.SLIME)) this.ticksSinceSlime = 0;
        else ++this.ticksSinceSlime;

        final GameMode mode = data.getPlayer().getGameMode();

        // Bounces, knockback, water, ladders and the like all move the player upwards by other means.
        if (position.isTeleported() || mode == GameMode.CREATIVE || Compat.isSpectator(mode)
                || this.ticksSinceSlime < 40
                || data.getVelocityTracker().getTicksSinceVelocity() < 40
                || data.getVelocityTracker().getTicksSinceExplosion() < 40
                || this.isExempt(ExemptType.JOIN, ExemptType.FLIGHT, ExemptType.VEHICLE, ExemptType.BOAT,
                        ExemptType.PISTON, ExemptType.CHUNK, ExemptType.LIQUID, ExemptType.CLIMBABLE,
                        ExemptType.WEB)) {
            this.groundY = y;
            buffer.reset();
            return;
        }

        if (position.isOnGround()) {
            this.groundY = y;
            buffer.decreaseBy(0.5D);
            return;
        }

        if (Double.isNaN(this.groundY)) return;

        final int boost = data.getAttributeTracker().getPotionLevel(PotionEffectType.JUMP);
        final double max = maxJumpHeight(boost) + AntiHaxerman.get(ConfigManager.class).getHighJumpTolerance();
        final double height = y - this.groundY;

        if (height > max) {
            if (buffer.increase() > 3) {
                this.fail("Height: %.3f Max: %.3f", height, max);
                buffer.reset();

                // Count the next jump from here.
                this.groundY = y;
            }
        } else {
            buffer.decreaseBy(0.25D);
        }
    }

    // Follows a jump's vertical speed until it starts falling and adds up the climb.
    private double maxJumpHeight(final int boost) {
        double velocity = 0.42D + 0.1D * boost;
        double height = 0.0D;

        while (velocity > 0.0D) {
            height += velocity;
            velocity = (velocity - 0.08D) * 0.98D;
        }

        return height;
    }
}
