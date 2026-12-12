package me.tecnio.ahm.check.impl.bedaura;

import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.BreakCheck;
import me.tecnio.ahm.data.PlayerData;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;

@CheckManifest(name = "BedAura", type = "A", description = "Detects breaking a fully covered bed.", threshold = 3)
public final class BedAuraA extends Check implements BreakCheck {

    // Indexed by the direction bits of the bed's data value.
    private static final BlockFace[] FACING = {BlockFace.SOUTH, BlockFace.WEST, BlockFace.NORTH, BlockFace.EAST};
    private static final BlockFace[] SIDES =
            {BlockFace.UP, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};

    public BedAuraA(final PlayerData data) {
        super(data);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void handleBreak(final Block block) {
        if (block.getType() != Material.BED_BLOCK) return;

        final int value = block.getData();
        final BlockFace facing = FACING[value & 3];
        final Block other = block.getRelative((value & 8) == 0 ? facing : facing.getOppositeFace());

        if (isExposed(block) || isExposed(other)) return;

        this.fail("Broke a covered bed at %s %s %s", block.getX(), block.getY(), block.getZ());
    }

    private boolean isExposed(final Block half) {
        for (final BlockFace face : SIDES) {
            final Material type = half.getRelative(face).getType();

            if (type == Material.BED_BLOCK) continue;

            // Anything that is not a full cube might leave a gap to hit through.
            if (!type.isOccluding() && type != Material.GLASS && type != Material.STAINED_GLASS
                    && type != Material.GLOWSTONE && type != Material.LEAVES && type != Material.LEAVES_2) {
                return true;
            }
        }

        return false;
    }
}
