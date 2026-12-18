package me.tecnio.ahm.util.world;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.Vector;

/**
 * The one line-of-sight test, used by every check that asks whether something is behind a block.
 */
public final class RayUtil {

    private static final double STEP = 0.05D;

    private RayUtil() {
    }

    /** Walks from one point to the other. Only full opaque cubes block the way, to stay lenient. */
    public static boolean isClear(final World world, final Vector from, final Vector to) {
        return isClear(world, from, to, 0.0D);
    }

    /** Same, but blocks within {@code endMargin} of the target are ignored. */
    public static boolean isClear(final World world, final Vector from, final Vector to, final double endMargin) {
        final Vector step = to.clone().subtract(from);
        final double length = step.length();

        final int steps = (int) ((length - endMargin) / STEP);
        step.multiply(STEP / Math.max(length, STEP));

        final Vector point = from.clone();

        for (int i = 0; i < steps; i++) {
            point.add(step);

            final Block block = BlockUtil.getBlockAsync(new Location(world, point.getX(), point.getY(), point.getZ()));

            if (block != null && block.getType().isOccluding()) return false;
        }

        return true;
    }
}
