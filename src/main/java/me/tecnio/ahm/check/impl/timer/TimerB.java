package me.tecnio.ahm.check.impl.timer;

import ac.artemis.packet.spigot.wrappers.GPacket;
import ac.artemis.packet.wrapper.client.PacketPlayClientFlying;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PacketCheck;
import me.tecnio.ahm.check.type.TeleportSensitive;
import me.tecnio.ahm.data.PlayerData;

import java.util.ArrayList;
import java.util.List;

/**
 * Collects the arrival times of 50 movement packets and measures how spread out they are.
 * Packets sent every 50 ms spread out to about 721. A faster game squeezes them below 710, and
 * a consistent result on two windows in a row is flagged.
 */
@CheckManifest(name = "Timer", type = "B", description = "Detects if the player's game speeds up.",
        threshold = 10)
public final class TimerB extends Check implements PacketCheck, TeleportSensitive {

    private static final int WINDOW = 50;
    private static final double MAX_DEVIATION = 710.0D;
    private static final double MAX_CHANGE = 20.0D;

    private final List<Long> times = new ArrayList<>(WINDOW);
    private double lastDeviation;

    public TimerB(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final GPacket packet) {
        if (!(packet instanceof PacketPlayClientFlying)) return;

        // Teleports are counted like any other packet.
        this.times.add(System.currentTimeMillis());

        if (this.times.size() < WINDOW) return;

        final double deviation = deviation(this.times);

        if (deviation <= MAX_DEVIATION && Math.abs(deviation - this.lastDeviation) < MAX_CHANGE) {
            if (buffer.increase() > 2) {
                this.fail("deviation: %.2f", deviation);
            }
        } else {
            buffer.reset();
        }

        this.lastDeviation = deviation;
        this.times.clear();
    }

    private double deviation(final List<Long> values) {
        double mean = 0.0D;
        for (final long value : values) mean += value;
        mean /= values.size();

        double variance = 0.0D;
        for (final long value : values) variance += (value - mean) * (value - mean);

        return Math.sqrt(variance / values.size());
    }
}
