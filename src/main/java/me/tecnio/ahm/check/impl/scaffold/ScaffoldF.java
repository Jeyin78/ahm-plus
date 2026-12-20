package me.tecnio.ahm.check.impl.scaffold;

import ac.artemis.packet.spigot.wrappers.GPacket;
import cc.ghast.packet.wrapper.bukkit.BlockPosition;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientBlockPlace;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PacketCheck;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.util.world.BlockUtil;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

@CheckManifest(name = "Scaffold", type = "F", description = "Detects placing blocks against thin air (AirPlace).",
        threshold = 10)
public final class ScaffoldF extends Check implements PacketCheck {

    // A full block this close means the placement can be a lagging one, so it is let through.
    private static final int SAFE_DISTANCE = 2;

    public ScaffoldF(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final GPacket packet) {
        if (!(packet instanceof GPacketPlayClientBlockPlace)) return;

        final GPacketPlayClientBlockPlace place = (GPacketPlayClientBlockPlace) packet;

        // No direction means an item was used without clicking a block.
        if (!place.getDirection().isPresent() || !data.getPlayer().getItemInHand().getType().isBlock()) return;

        final World world = data.getPlayer().getWorld();
        final BlockPosition against = place.getPosition();

        final Block clicked = BlockUtil.getBlockAsync(new Location(world, against.getX(), against.getY(), against.getZ()));

        // Unloaded chunks cannot be judged, and anything but air can really be clicked.
        if (clicked == null || clicked.getType() != Material.AIR) return;

        if (hasFullBlockNear(world, against)) return;

        this.fail("Placed against air at %s %s %s", against.getX(), against.getY(), against.getZ());
    }

    private boolean hasFullBlockNear(final World world, final BlockPosition center) {
        for (int x = -SAFE_DISTANCE; x <= SAFE_DISTANCE; x++) {
            for (int y = -SAFE_DISTANCE; y <= SAFE_DISTANCE; y++) {
                for (int z = -SAFE_DISTANCE; z <= SAFE_DISTANCE; z++) {
                    final Block block = BlockUtil.getBlockAsync(
                            new Location(world, center.getX() + x, center.getY() + y, center.getZ() + z));

                    // A missing block is an unloaded chunk, which is treated the same as a full block.
                    if (block == null || block.getType().isOccluding()) return true;
                }
            }
        }

        return false;
    }
}
