package me.tecnio.ahm.check.impl.scaffold;

import ac.artemis.packet.spigot.wrappers.GPacket;
import ac.artemis.packet.wrapper.client.PacketPlayClientFlying;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientBlockPlace;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PacketCheck;
import me.tecnio.ahm.data.PlayerData;

@CheckManifest(name = "Scaffold", type = "D", description = "Checks for snapping rotations while placing.",
        threshold = 10, maxBuffer = 4)
public final class ScaffoldD extends Check implements PacketCheck {

    // Degrees: how far the view must jump away, and how close it must come back.
    private static final float SNAP = 30.0F, RETURN = 8.0F;

    // Rotations of the last four ticks, oldest first.
    private final float[] yaws = new float[4], pitches = new float[4];
    private int samples;
    private boolean placed, evaluate;

    public ScaffoldD(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final GPacket packet) {
        if (packet instanceof GPacketPlayClientBlockPlace) {
            final GPacketPlayClientBlockPlace place = (GPacketPlayClientBlockPlace) packet;

            if (place.getDirection().isPresent() && data.getPlayer().getItemInHand().getType().isBlock()) {
                this.placed = true;
            }
        } else if (packet instanceof PacketPlayClientFlying) {
            if (data.getPositionTracker().isTeleported() || data.getPlayer().isInsideVehicle()) {
                this.samples = 0;
                this.placed = this.evaluate = false;
                return;
            }

            System.arraycopy(this.yaws, 1, this.yaws, 0, 3);
            System.arraycopy(this.pitches, 1, this.pitches, 0, 3);
            this.yaws[3] = data.getRotationTracker().getYaw();
            this.pitches[3] = data.getRotationTracker().getPitch();
            this.samples = Math.min(4, this.samples + 1);

            // Judge one tick after the place, once we can see the view come back.
            if (this.evaluate && this.samples == 4) {
                if (isSnap(0) || isSnap(1)) {
                    if (buffer.increase() > 1) {
                        this.fail("Snapped away and back while placing");
                    }
                } else {
                    buffer.decreaseBy(0.1D);
                }
            }

            this.evaluate = this.placed;
            this.placed = false;
        }
    }

    private boolean isSnap(final int start) {
        return angle(start, start + 1) > SNAP
                && angle(start + 1, start + 2) > SNAP
                && angle(start, start + 2) < RETURN;
    }

    private float angle(final int first, final int second) {
        float yaw = Math.abs(this.yaws[first] - this.yaws[second]) % 360.0F;
        if (yaw > 180.0F) yaw = 360.0F - yaw;

        return (float) Math.hypot(yaw, this.pitches[first] - this.pitches[second]);
    }
}
