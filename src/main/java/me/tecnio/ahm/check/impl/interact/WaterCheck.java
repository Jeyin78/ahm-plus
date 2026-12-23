package me.tecnio.ahm.check.impl.interact;

import me.tecnio.ahm.util.Compat;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.type.PositionCheck;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.exempt.ExemptType;
import me.tecnio.ahm.update.PositionUpdate;
import me.tecnio.ahm.util.world.BlockUtil;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;

/**
 * Shared logic for limits that apply while a player is in or on liquid.
 */
abstract class WaterCheck extends Check implements PositionCheck {

    private int ticks;

    WaterCheck(final PlayerData data) {
        super(data);
    }

    abstract void checkSpeed(Location location);

    /** Ticks allowed for momentum from land or a fall to wear off. */
    abstract int graceTicks();

    @Override
    public void handle(final PositionUpdate update) {
        if (!update.isPosition()) return;

        final Location location = data.getPositionTracker().getLocation();

        if (location == null || Compat.isSpectator(data.getPlayer().getGameMode())
                || data.getVelocityTracker().getTicksSinceVelocity() < 20
                || data.getVelocityTracker().getTicksSinceExplosion() < 20
                || this.isExempt(ExemptType.JOIN, ExemptType.TELEPORT, ExemptType.TELEPORTED_RECENTLY,
                        ExemptType.FLIGHT, ExemptType.VEHICLE, ExemptType.BOAT, ExemptType.PISTON,
                        ExemptType.CHUNK)
                // Feet in liquid, or hovering just above it.
                || !(isLiquidAt(location, 0.0D) || isLiquidAt(location, -0.3D))) {
            this.ticks = 0;
            buffer.decreaseBy(0.25D);
            return;
        }

        if (++this.ticks > graceTicks()) checkSpeed(location);
    }

    private boolean isLiquidAt(final Location location, final double offset) {
        final Block block = BlockUtil.getBlockAsync(location.clone().add(0.0D, offset, 0.0D));

        return block != null && BlockUtil.isLiquid(block.getType());
    }

    // A solid block beside or under the player, such as a ledge or a shallow floor.
    final boolean isNearSolid(final Location location) {
        for (double x = -0.5D; x <= 0.5D; x += 0.5D) {
            for (double z = -0.5D; z <= 0.5D; z += 0.5D) {
                for (final double y : new double[]{-0.5D, 0.0D, 0.5D}) {
                    final Block block = BlockUtil.getBlockAsync(location.clone().add(x, y, z));

                    if (block == null || block.getType().isSolid()
                            || block.getType().name().equals("WATER_LILY")) return true;
                }
            }
        }

        return false;
    }
}
