package me.tecnio.ahm.check.impl.scaffold;

import ac.artemis.packet.spigot.wrappers.GPacket;
import ac.artemis.packet.wrapper.client.PacketPlayClientFlying;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientBlockPlace;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientEntityAction;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PacketCheck;
import me.tecnio.ahm.data.PlayerData;

import java.util.ArrayDeque;
import java.util.Deque;

@CheckManifest(name = "Scaffold", type = "C", description = "Checks for robotic sneaking while bridging.",
        threshold = 10)
public final class ScaffoldC extends Check implements PacketCheck {

    private static final int SAMPLES = 10;
    // Flag only if the sneaks are both very short and very regular.
    private static final double MAX_AVERAGE_TICKS = 3.5D;
    private static final double MAX_DEVIATION = 0.75D;

    private final Deque<Integer> durations = new ArrayDeque<>();

    private int tick, sneakStart = -1, lastBridgePlace = -100;

    public ScaffoldC(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final GPacket packet) {
        if (packet instanceof PacketPlayClientFlying) {
            ++this.tick;
        } else if (packet instanceof GPacketPlayClientBlockPlace) {
            final GPacketPlayClientBlockPlace place = (GPacketPlayClientBlockPlace) packet;

            // Only blocks placed below the feet count as bridging.
            if (place.getDirection().isPresent() && data.getPlayer().getItemInHand().getType().isBlock()
                    && place.getPosition().getY() < data.getPositionTracker().getY()) {
                this.lastBridgePlace = this.tick;
            }
        } else if (packet instanceof GPacketPlayClientEntityAction) {
            switch (((GPacketPlayClientEntityAction) packet).getAction()) {
                case START_SNEAKING:
                    this.sneakStart = this.tick;
                    break;

                case STOP_SNEAKING:
                    if (this.sneakStart >= 0 && this.tick - this.lastBridgePlace <= 10) {
                        sample(this.tick - this.sneakStart);
                    }

                    this.sneakStart = -1;
                    break;

                default:
                    break;
            }
        }
    }

    private void sample(final int duration) {
        this.durations.add(duration);

        if (this.durations.size() < SAMPLES) return;

        final double average = this.durations.stream().mapToInt(Integer::intValue).average().orElse(0.0D);
        final double deviation = Math.sqrt(this.durations.stream()
                .mapToDouble(value -> (value - average) * (value - average)).sum() / SAMPLES);

        if (average <= MAX_AVERAGE_TICKS && deviation <= MAX_DEVIATION) {
            this.fail("Average: %.2f Deviation: %.2f", average, deviation);
        }

        this.durations.clear();
    }
}
