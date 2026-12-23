package me.tecnio.ahm.check.impl.interact;

import me.tecnio.ahm.util.Compat;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PositionCheck;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.exempt.ExemptType;
import me.tecnio.ahm.update.PositionUpdate;
import me.tecnio.ahm.util.world.BlockUtil;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;

@CheckManifest(name = "Interact", type = "E", description = "Detects walking on water (Jesus).",
        threshold = 10)
public final class InteractE extends Check implements PositionCheck {

    public InteractE(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final PositionUpdate update) {
        final Location location = data.getPositionTracker().getLocation();

        if (location == null || Compat.isSpectator(data.getPlayer().getGameMode())
                || data.getVelocityTracker().getTicksSinceVelocity() < 20
                || data.getVelocityTracker().getTicksSinceExplosion() < 20
                || this.isExempt(ExemptType.JOIN, ExemptType.TELEPORT, ExemptType.TELEPORTED_RECENTLY,
                        ExemptType.FLIGHT, ExemptType.VEHICLE, ExemptType.BOAT, ExemptType.PISTON,
                        ExemptType.CHUNK)) {
            buffer.reset();
            return;
        }

        // A player who swims or floats normally keeps dipping into the water.
        final boolean still = Math.abs(data.getPositionTracker().getDeltaY()) < 0.08D;

        if (isAboveWater(location) && (still || data.getPositionTracker().isOnGround())) {
            if (buffer.increase() > 10) {
                this.fail("Stayed on top of liquid, dy=%.3f", data.getPositionTracker().getDeltaY());
                buffer.reset();
            }
        } else {
            buffer.decreaseBy(0.5D);
        }
    }

    // Liquid just below the feet, and nothing within reach that could hold the player up.
    private boolean isAboveWater(final Location location) {
        boolean liquid = false;

        for (double x = -0.3D; x <= 0.3D; x += 0.3D) {
            for (double z = -0.3D; z <= 0.3D; z += 0.3D) {
                // Feet level, just below, and one and a half below for fences and walls.
                for (final double y : new double[]{0.05D, -0.3D, -1.5D}) {
                    final Block block = BlockUtil.getBlockAsync(location.clone().add(x, y, z));
                    if (block == null) return false;

                    final boolean isLiquid = BlockUtil.isLiquid(block.getType());

                    // Feet inside liquid means the player is in it, not on it.
                    if (y > 0.0D && isLiquid) return false;

                    if (y == -0.3D && isLiquid) liquid = true;
                    else if (!isLiquid && (block.getType().isSolid() || isSupport(block))) return false;
                }
            }
        }

        return liquid;
    }

    // Blocks that are not solid but can still be stood on or climbed.
    private boolean isSupport(final Block block) {
        final String name = block.getType().name();

        return name.equals("WATER_LILY") || name.equals("CARPET") || name.equals("SNOW")
                || name.equals("LADDER") || name.equals("VINE") || name.equals("WEB");
    }
}
