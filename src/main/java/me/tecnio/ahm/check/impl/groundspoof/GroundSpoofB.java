package me.tecnio.ahm.check.impl.groundspoof;

import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PositionCheck;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.exempt.ExemptType;
import me.tecnio.ahm.update.PositionUpdate;
import me.tecnio.ahm.util.world.BlockUtil;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;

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
                || data.getPlayer().getGameMode() == GameMode.SPECTATOR
                || this.isExempt(ExemptType.JOIN, ExemptType.FLIGHT, ExemptType.VEHICLE, ExemptType.BOAT,
                        ExemptType.PISTON, ExemptType.CHUNK)
                || !isOnlyAirBelow(location)) {
            buffer.decreaseBy(0.5D);
            return;
        }

        // Several ticks in a row, so a block the server has only just received does not flag.
        if (buffer.increase() > 5) {
            this.fail("On ground with only air below, y=%.3f", location.getY());
            buffer.reset();
        }
    }

    // Checks the player's whole footprint, down far enough to include fences.
    private boolean isOnlyAirBelow(final Location location) {
        for (double x = -0.5D; x <= 0.5D; x += 0.5D) {
            for (double z = -0.5D; z <= 0.5D; z += 0.5D) {
                for (final double y : new double[]{0.05D, -0.1D, -0.6D, -1.5D}) {
                    final Block block = BlockUtil.getBlockAsync(location.clone().add(x, y, z));

                    if (block == null || block.getType() != Material.AIR) return false;
                }
            }
        }

        return true;
    }
}
