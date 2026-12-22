package me.tecnio.ahm.check.impl.scaffold;

import ac.artemis.packet.spigot.wrappers.GPacket;
import ac.artemis.packet.wrapper.client.PacketPlayClientFlying;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientBlockPlace;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PacketCheck;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.data.PlayerData;

@CheckManifest(name = "Scaffold", type = "G", description = "Detects very fast rotations while placing blocks.",
        threshold = 10, maxBuffer = 5)
public final class ScaffoldG extends Check implements PacketCheck {

    private boolean placed, hasLast;
    private float lastYaw, lastPitch;

    public ScaffoldG(final PlayerData data) {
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
            final float yaw = data.getRotationTracker().getYaw();
            final float pitch = data.getRotationTracker().getPitch();

            // The place packet comes before the rotation of its tick, so the turn is judged here.
            if (this.placed && this.hasLast && !data.getPositionTracker().isTeleported()
                    && !data.getPlayer().isInsideVehicle()) {
                float yawDelta = Math.abs(yaw - this.lastYaw) % 360.0F;
                if (yawDelta > 180.0F) yawDelta = 360.0F - yawDelta;

                final double turn = Math.hypot(yawDelta, pitch - this.lastPitch);
                final double max = AntiHaxerman.get(ConfigManager.class).getMaxScaffoldRotation();

                if (turn > max) {
                    if (buffer.increase() > 1) {
                        this.fail("Rotation: %.1f Max: %.1f", turn, max);
                    }
                } else {
                    buffer.decreaseBy(0.1D);
                }
            }

            this.placed = false;
            this.hasLast = true;
            this.lastYaw = yaw;
            this.lastPitch = pitch;
        }
    }
}
