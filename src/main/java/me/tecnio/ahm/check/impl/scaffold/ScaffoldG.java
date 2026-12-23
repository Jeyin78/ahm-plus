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

import java.util.ArrayDeque;
import java.util.Deque;

@CheckManifest(name = "Scaffold", type = "G", description = "Detects very fast rotations while placing blocks.",
        threshold = 10, maxBuffer = 50)
public final class ScaffoldG extends Check implements PacketCheck {

    // Yaw change, pitch change and combined turn of each recent tick, newest last.
    private final Deque<double[]> recent = new ArrayDeque<>();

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
            final ConfigManager config = AntiHaxerman.get(ConfigManager.class);

            final float yaw = data.getRotationTracker().getYaw();
            final float pitch = data.getRotationTracker().getPitch();

            if (data.getPositionTracker().isTeleported() || data.getPlayer().isInsideVehicle()) {
                this.recent.clear();
                this.placed = false;
            } else if (this.hasLast) {
                float yawDelta = Math.abs(yaw - this.lastYaw) % 360.0F;
                if (yawDelta > 180.0F) yawDelta = 360.0F - yawDelta;

                final double pitchDelta = Math.abs(pitch - this.lastPitch);

                this.recent.addLast(new double[]{yawDelta, pitchDelta, Math.hypot(yawDelta, pitchDelta)});
                while (this.recent.size() > config.getScaffoldWindow()) this.recent.removeFirst();

                // The place packet comes before the rotation of its tick, so it is judged here.
                if (this.placed) evaluate(config);
            }

            this.placed = false;
            this.hasLast = true;
            this.lastYaw = yaw;
            this.lastPitch = pitch;
        }
    }

    private void evaluate(final ConfigManager config) {
        // The fastest turn within the window counts, so a snap just before the placement is seen too.
        double yaw = 0.0D, pitch = 0.0D, turn = 0.0D;

        for (final double[] tick : this.recent) {
            yaw = Math.max(yaw, tick[0]);
            pitch = Math.max(pitch, tick[1]);
            turn = Math.max(turn, tick[2]);
        }

        // A limit of 0 or less turns that limit off.
        final boolean tooFast = (config.getMaxScaffoldRotation() > 0.0D && turn > config.getMaxScaffoldRotation())
                || (config.getMaxScaffoldYaw() > 0.0D && yaw > config.getMaxScaffoldYaw())
                || (config.getMaxScaffoldPitch() > 0.0D && pitch > config.getMaxScaffoldPitch());

        if (tooFast) {
            if (buffer.increase() >= config.getScaffoldBuffer()) {
                this.fail("Turn: %.1f Yaw: %.1f Pitch: %.1f", turn, yaw, pitch);
                buffer.reset();
            }
        } else {
            buffer.decreaseBy(0.1D);
        }
    }
}
