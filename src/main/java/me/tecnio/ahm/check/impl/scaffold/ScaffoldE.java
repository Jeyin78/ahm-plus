package me.tecnio.ahm.check.impl.scaffold;

import ac.artemis.packet.spigot.wrappers.GPacket;
import ac.artemis.packet.wrapper.client.PacketPlayClientFlying;
import cc.ghast.packet.wrapper.bukkit.BlockPosition;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientBlockPlace;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PacketCheck;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.util.world.BlockUtil;
import org.bukkit.Location;
import org.bukkit.block.Block;

@CheckManifest(name = "Scaffold", type = "E", description = "Checks for placing against a face that cannot be seen.",
        threshold = 10)
public final class ScaffoldE extends Check implements PacketCheck {

    // How far past a face's plane the eyes may be, to absorb rounding.
    private static final double TOLERANCE = 0.1D;

    private BlockPosition pending;
    private int face;
    private double lastX, lastY, lastZ;

    public ScaffoldE(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final GPacket packet) {
        if (packet instanceof GPacketPlayClientBlockPlace) {
            final GPacketPlayClientBlockPlace place = (GPacketPlayClientBlockPlace) packet;

            if (place.getDirection().isPresent() && data.getPlayer().getItemInHand().getType().isBlock()) {
                this.pending = place.getPosition();
                // The order is down, up, north, south, west, east.
                this.face = place.getDirection().get().ordinal();
            }
        } else if (packet instanceof PacketPlayClientFlying) {
            final double x = data.getPositionTracker().getX();
            final double y = data.getPositionTracker().getY();
            final double z = data.getPositionTracker().getZ();

            // Only full blocks have faces on the edge of their cell. A ladder, stairs or a fence
            // has its faces somewhere else, so those are left alone.
            if (this.pending != null && this.face < 6 && !data.getPlayer().isInsideVehicle()
                    && isFullBlock()
                    && !data.getPositionTracker().isTeleported()) {
                // The place packet comes before this tick's position, so accept either tick.
                final boolean visible = isVisible(x, y, z) || isVisible(this.lastX, this.lastY, this.lastZ);

                if (!visible) {
                    if (buffer.increase() > 1) {
                        this.fail("Face: %s Block: %s %s %s", this.face,
                                this.pending.getX(), this.pending.getY(), this.pending.getZ());
                    }
                } else {
                    buffer.decreaseBy(0.25D);
                }
            }

            this.pending = null;
            this.lastX = x;
            this.lastY = y;
            this.lastZ = z;
        }
    }

    private boolean isFullBlock() {
        final Block block = BlockUtil.getBlockAsync(new Location(data.getPlayer().getWorld(),
                this.pending.getX(), this.pending.getY(), this.pending.getZ()));

        return block != null && block.getType().isOccluding();
    }

    // A face can only be seen from the side its plane points to.
    private boolean isVisible(final double x, final double y, final double z) {
        final int bx = this.pending.getX(), by = this.pending.getY(), bz = this.pending.getZ();

        // Standing and sneaking eye heights.
        for (final double eye : new double[]{y + 1.62D, y + 1.54D}) {
            switch (this.face) {
                case 0: if (eye < by + TOLERANCE) return true; break;
                case 1: if (eye > by + 1.0D - TOLERANCE) return true; break;
                case 2: if (z < bz + TOLERANCE) return true; break;
                case 3: if (z > bz + 1.0D - TOLERANCE) return true; break;
                case 4: if (x < bx + TOLERANCE) return true; break;
                case 5: if (x > bx + 1.0D - TOLERANCE) return true; break;
                default: return true;
            }
        }

        return false;
    }
}
