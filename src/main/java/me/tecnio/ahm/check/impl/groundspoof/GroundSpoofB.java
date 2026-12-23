package me.tecnio.ahm.check.impl.groundspoof;

import me.tecnio.ahm.util.Compat;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PositionCheck;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.exempt.ExemptType;
import me.tecnio.ahm.update.PositionUpdate;
import me.tecnio.ahm.util.world.GroundUtil;
import org.bukkit.GameMode;
import org.bukkit.Location;

@CheckManifest(name = "GroundSpoof", type = "B", description = "Detects standing on air (Collide fly).",
        threshold = 10, maxBuffer = 10)
public final class GroundSpoofB extends Check implements PositionCheck {

    public GroundSpoofB(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final PositionUpdate update) {
        final Location location = data.getPositionTracker().getLocation();

        if (location == null || !data.getPositionTracker().isOnGround()
                || Compat.isSpectator(data.getPlayer().getGameMode())
                || this.isExempt(ExemptType.JOIN, ExemptType.FLIGHT, ExemptType.VEHICLE, ExemptType.BOAT,
                        ExemptType.PISTON, ExemptType.CHUNK)
                || !GroundUtil.isAirBelow(location, 0.5D, 0.05D, -0.1D, -0.6D, -1.5D)) {
            buffer.decreaseBy(0.5D);
            return;
        }

        // Several ticks in a row, so a block the server has only just received does not flag.
        if (buffer.increase() > 5) {
            this.fail("On ground with only air below, y=%.3f", location.getY());
            buffer.reset();
        }
    }
}
