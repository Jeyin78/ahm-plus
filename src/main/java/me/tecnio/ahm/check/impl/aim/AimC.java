package me.tecnio.ahm.check.impl.aim;

import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.RotationCheck;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.data.tracker.impl.RotationTracker;
import me.tecnio.ahm.exempt.ExemptType;
import me.tecnio.ahm.update.RotationUpdate;

/**
 * A real mouse can only turn the view in whole steps whose size depends on the sensitivity. Once
 * that step is known, a rotation that is not a whole number of steps did not come from a mouse.
 */
@CheckManifest(name = "Aim", type = "C", description = "Detects rotations that break the mouse step (GCD flaws).",
        threshold = 10, maxBuffer = 20)
public final class AimC extends Check implements RotationCheck {

    // Ticks the same sensitivity must be measured before it is trusted.
    private static final int TRUSTED_AFTER = 20;

    private int knownSensitivity = -1, stableTicks;

    public AimC(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final RotationUpdate update) {
        final RotationTracker tracker = data.getRotationTracker();

        // The tracker gives up on a sensitivity as soon as a rotation does not fit it, so the
        // last one that held steady is remembered here.
        if (tracker.getSensitivity() != -1) {
            if (tracker.getCalcSensitivity() == this.knownSensitivity) {
                ++this.stableTicks;
            } else {
                this.knownSensitivity = tracker.getCalcSensitivity();
                this.stableTicks = 0;
            }
        }

        if (this.isExempt(ExemptType.AIM, ExemptType.TELEPORT, ExemptType.JOIN)
                || this.knownSensitivity < 0 || this.stableTicks < TRUSTED_AFTER) return;

        // Pitch stops at 90 degrees, so those rotations are cut short.
        if (Math.abs(update.getPitch()) >= 90.0F || Math.abs(update.getLastPitch()) >= 90.0F) return;

        final double f = Math.pow((this.knownSensitivity / 142.0D) * 0.6D + 0.2D, 3.0D) * 8.0D * 0.15D;

        final double pitchDelta = update.getDeltaPitch();
        final double yawDelta = tracker.circularDistance(update.getYaw(), update.getLastYaw());

        final boolean flawed = breaksStep(pitchDelta, f, Math.max(Math.abs(update.getPitch()), Math.abs(update.getLastPitch())))
                || breaksStep(yawDelta, f, Math.max(Math.abs(update.getYaw()), Math.abs(update.getLastYaw())));

        if (flawed) {
            if (buffer.increase() > 8) {
                this.fail("Sensitivity: %s Pitch: %.5f Yaw: %.5f", this.knownSensitivity, pitchDelta, yawDelta);
                buffer.reset();
            }
        } else if (pitchDelta > 0.0D || yawDelta > 0.0D) {
            buffer.decreaseBy(0.5D);
        }
    }

    // True if a rotation is further from a whole number of steps than float rounding explains.
    private boolean breaksStep(final double delta, final double step, final double angle) {
        if (delta <= 0.0D) return false;

        final double error = angle * 3.814697265625E-6D + 1.0E-5D;
        final double offset = Math.abs(delta - Math.round(delta / step) * step);

        return offset > error;
    }
}
