package me.tecnio.ahm.check.impl.bedaura;

import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.BreakCheck;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.util.world.RayUtil;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.util.Vector;

@CheckManifest(name = "BedAura", type = "B", description = "Ray traces for beds broken through blocks.",
        threshold = 3)
public final class BedAuraB extends Check implements BreakCheck {

    private static final BlockFace[] FACING = {BlockFace.SOUTH, BlockFace.WEST, BlockFace.NORTH, BlockFace.EAST};

    // Points on a bed's top: the middle and four corners pulled in from the edges.
    private static final double[][] POINTS = {
            {0.5D, 0.5D}, {0.15D, 0.15D}, {0.85D, 0.15D}, {0.15D, 0.85D}, {0.85D, 0.85D},
            {0.5D, 0.15D}, {0.5D, 0.85D}, {0.15D, 0.5D}, {0.85D, 0.5D}
    };

    public BedAuraB(final PlayerData data) {
        super(data);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void handleBreak(final Block block) {
        if (block.getType() != Material.BED_BLOCK) return;

        final int value = block.getData();
        final BlockFace facing = FACING[value & 3];
        final Block other = block.getRelative((value & 8) == 0 ? facing : facing.getOppositeFace());

        final Vector eye = data.getPlayer().getEyeLocation().toVector();

        // The bed counts as visible if any point on either half can be seen.
        if (canSee(eye, block) || canSee(eye, other)) return;

        this.fail("No line of sight to the bed at %s %s %s", block.getX(), block.getY(), block.getZ());
    }

    private boolean canSee(final Vector eye, final Block half) {
        for (final double[] point : POINTS) {
            final Vector target = new Vector(half.getX() + point[0], half.getY() + 0.5D, half.getZ() + point[1]);

            // Blocks right next to the bed are ignored, so grazing a corner at a sharp angle
            // does not count. A bed boxed in completely is BedAura A's job.
            if (RayUtil.isClear(half.getWorld(), eye, target, 1.0D)) return true;
        }

        return false;
    }
}
