package me.tecnio.ahm.util.world;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;

/**
 * The one place that decides whether there is nothing under a player.
 */
public final class GroundUtil {

    private GroundUtil() {
    }

    /**
     * True if every sampled block is air. The footprint reaches {@code radius} from the position in
     * x and z, so a wider radius is more forgiving at block edges. Offsets are heights relative
     * to the position.
     */
    public static boolean isAirBelow(final Location location, final double radius, final double... offsets) {
        final double step = radius / 2.0D;

        for (double x = -radius; x <= radius + 1.0E-9D; x += step) {
            for (double z = -radius; z <= radius + 1.0E-9D; z += step) {
                for (final double y : offsets) {
                    final Block block = BlockUtil.getBlockAsync(location.clone().add(x, y, z));

                    if (block == null || block.getType() != Material.AIR) return false;
                }
            }
        }

        return true;
    }
}
