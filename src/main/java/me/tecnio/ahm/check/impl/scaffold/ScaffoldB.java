package me.tecnio.ahm.check.impl.scaffold;

import ac.artemis.packet.spigot.wrappers.GPacket;
import ac.artemis.packet.wrapper.client.PacketPlayClientFlying;
import cc.ghast.packet.wrapper.bukkit.BlockPosition;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientBlockPlace;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PacketCheck;
import me.tecnio.ahm.data.PlayerData;
import org.bukkit.util.Vector;

@CheckManifest(name = "Scaffold", type = "B", description = "Checks if the player looks at the block placed on.",
        threshold = 10, maxBuffer = 5)
public final class ScaffoldB extends Check implements PacketCheck {

    // Extra room around the block to absorb movement and rounding differences.
    private static final double MARGIN = 0.2D;

    private BlockPosition pending;
    private float lastYaw, lastPitch;
    private double lastX, lastY, lastZ;

    public ScaffoldB(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final GPacket packet) {
        if (packet instanceof GPacketPlayClientBlockPlace) {
            final GPacketPlayClientBlockPlace place = (GPacketPlayClientBlockPlace) packet;

            // No direction means an item was used without clicking a block.
            if (place.getDirection().isPresent() && data.getPlayer().getItemInHand().getType().isBlock()) {
                this.pending = place.getPosition();
            }
        } else if (packet instanceof PacketPlayClientFlying) {
            final float yaw = data.getRotationTracker().getYaw();
            final float pitch = data.getRotationTracker().getPitch();
            final double x = data.getPositionTracker().getX();
            final double y = data.getPositionTracker().getY();
            final double z = data.getPositionTracker().getZ();

            // The place packet arrives before this tick's rotation, so accept either tick.
            if (this.pending != null && !data.getPlayer().isInsideVehicle()
                    && !data.getPositionTracker().isTeleported()) {
                final boolean looking = looksAt(x, y, z, yaw, pitch)
                        || looksAt(x, y, z, this.lastYaw, this.lastPitch)
                        || looksAt(this.lastX, this.lastY, this.lastZ, yaw, pitch)
                        || looksAt(this.lastX, this.lastY, this.lastZ, this.lastYaw, this.lastPitch);

                if (!looking) {
                    if (buffer.increase() > 2) {
                        this.fail("Yaw: %.1f Pitch: %.1f", yaw, pitch);
                    }
                } else {
                    buffer.decreaseBy(0.25D);
                }
            }

            this.pending = null;
            this.lastYaw = yaw;
            this.lastPitch = pitch;
            this.lastX = x;
            this.lastY = y;
            this.lastZ = z;
        }
    }

    private boolean looksAt(final double x, final double y, final double z, final float yaw, final float pitch) {
        // Standing and sneaking eye heights.
        return intersects(x, y + 1.62D, z, yaw, pitch) || intersects(x, y + 1.54D, z, yaw, pitch);
    }

    // Slab test of the view ray against the clicked block.
    private boolean intersects(final double x, final double y, final double z, final float yaw, final float pitch) {
        final double yawRad = Math.toRadians(yaw), pitchRad = Math.toRadians(pitch);

        final Vector direction = new Vector(-Math.sin(yawRad) * Math.cos(pitchRad), -Math.sin(pitchRad),
                Math.cos(yawRad) * Math.cos(pitchRad));

        final double[] origin = {x, y, z};
        final double[] ray = {direction.getX(), direction.getY(), direction.getZ()};
        final double[] min = {pending.getX() - MARGIN, pending.getY() - MARGIN, pending.getZ() - MARGIN};

        double near = 0.0D, far = 6.0D;

        for (int axis = 0; axis < 3; axis++) {
            final double max = min[axis] + 1.0D + MARGIN * 2.0D;

            if (Math.abs(ray[axis]) < 1.0E-9D) {
                if (origin[axis] < min[axis] || origin[axis] > max) return false;
                continue;
            }

            final double first = (min[axis] - origin[axis]) / ray[axis];
            final double second = (max - origin[axis]) / ray[axis];

            near = Math.max(near, Math.min(first, second));
            far = Math.min(far, Math.max(first, second));
        }

        return near <= far;
    }
}
