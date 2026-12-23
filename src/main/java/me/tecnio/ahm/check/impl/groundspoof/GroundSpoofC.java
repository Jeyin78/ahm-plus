package me.tecnio.ahm.check.impl.groundspoof;

import me.tecnio.ahm.util.Compat;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PositionCheck;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.exempt.ExemptType;
import me.tecnio.ahm.update.PositionUpdate;
import me.tecnio.ahm.util.world.GroundUtil;
import org.bukkit.GameMode;
import org.bukkit.Location;

@CheckManifest(name = "GroundSpoof", type = "C", description = "Detects jumping in mid-air (AirJump).",
        threshold = 20)
public final class GroundSpoofC extends Check implements PositionCheck {

    public GroundSpoofC(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final PositionUpdate update) {
        if (!update.isPosition()) return;

        final Location previous = data.getPositionTracker().getLastLocation();

        if (previous == null || Compat.isSpectator(data.getPlayer().getGameMode())
                || data.getVelocityTracker().getTicksSinceVelocity() < 20
                || data.getVelocityTracker().getTicksSinceExplosion() < 20
                || this.isExempt(ExemptType.JOIN, ExemptType.TELEPORT, ExemptType.FLIGHT, ExemptType.VEHICLE,
                        ExemptType.BOAT, ExemptType.PISTON, ExemptType.CHUNK)) return;

        // A block placed under the player is only on the server a moment later.
        if (AntiHaxerman.get(ConfigManager.class).isGroundSpoofCExemptPlacing()
                && System.currentTimeMillis() - data.getActionTracker().getLastPlaceTime() < 500L) return;

        final Location current = data.getPositionTracker().getLocation();
        final double speed = data.getPositionTracker().getDeltaY();
        final double last = data.getPositionTracker().getLastDeltaY();

        // In mid-air, vertical speed can only fall. A fresh upward push means a second jump.
        if (speed > 0.2D && speed > last + 0.1D && isAirAround(previous, current)) {
            this.fail("dy=%.3f last=%.3f", speed, last);
        }
    }

    // Nothing to push off from, at the old position or the new one. A footprint wider than
    // the player keeps jumps from the edge of a block from flagging.
    private boolean isAirAround(final Location previous, final Location current) {
        return current != null
                && GroundUtil.isAirBelow(previous, 0.8D, 0.05D, -0.1D, -0.6D)
                && GroundUtil.isAirBelow(current, 0.8D, -0.1D, -0.6D);
    }
}
