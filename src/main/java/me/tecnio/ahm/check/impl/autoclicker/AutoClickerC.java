package me.tecnio.ahm.check.impl.autoclicker;

import ac.artemis.packet.spigot.wrappers.GPacket;
import ac.artemis.packet.wrapper.client.PacketPlayClientFlying;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientArmAnimation;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientBlockDig;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PacketCheck;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.data.PlayerData;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Hands click unevenly, and an auto clicker does not. This measures how much the delay between
 * clicks varies over a run of clicks and flags a run that is both fast and too even.
 */
@CheckManifest(name = "AutoClicker", type = "C", description = "Detects click delays that are too consistent.",
        threshold = 10)
public final class AutoClickerC extends Check implements PacketCheck {

    private final Deque<Integer> delays = new ArrayDeque<>();

    private int tick, lastClick = -1, clicks;
    private boolean digging, dugThisTick;

    public AutoClickerC(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final GPacket packet) {
        if (packet instanceof GPacketPlayClientArmAnimation) {
            ++this.clicks;
        } else if (packet instanceof GPacketPlayClientBlockDig) {
            switch (((GPacketPlayClientBlockDig) packet).getType()) {
                case START_DESTROY_BLOCK:
                    this.digging = this.dugThisTick = true;
                    break;

                case ABORT_DESTROY_BLOCK:
                case STOP_DESTROY_BLOCK:
                    this.digging = false;
                    this.dugThisTick = true;
                    break;

                default:
                    break;
            }
        } else if (packet instanceof PacketPlayClientFlying) {
            // Mining swings the arm by itself, so it breaks the run instead of counting as clicks.
            if (this.digging || this.dugThisTick) {
                this.delays.clear();
                this.lastClick = -1;
            } else if (this.clicks > 0) {
                record(this.clicks);
            }

            this.clicks = 0;
            this.dugThisTick = false;
            ++this.tick;
        }
    }

    private void record(final int clicksThisTick) {
        final ConfigManager config = AntiHaxerman.get(ConfigManager.class);

        for (int i = 0; i < clicksThisTick; i++) {
            // Extra clicks inside one tick have no delay between them.
            final int delay = i == 0 && this.lastClick >= 0 ? this.tick - this.lastClick : 0;

            // A pause ends the run.
            if (delay > 10) this.delays.clear();
            else if (this.lastClick >= 0 || i > 0) this.delays.addLast(delay);

            while (this.delays.size() > config.getClickSamples()) this.delays.removeFirst();

            if (this.delays.size() == config.getClickSamples()) evaluate(config);
        }

        this.lastClick = this.tick;
    }

    private void evaluate(final ConfigManager config) {
        double mean = 0.0D;
        for (final int delay : this.delays) mean += delay;
        mean /= this.delays.size();

        double variance = 0.0D;
        for (final int delay : this.delays) variance += (delay - mean) * (delay - mean);
        final double deviation = Math.sqrt(variance / this.delays.size());

        // Fast and even. Slow clicking is left alone, as it is easy to keep steady by hand.
        if (mean <= config.getClickMaxDelay() && deviation <= config.getClickMaxDeviation()) {
            this.fail("Average: %.2f Deviation: %.3f", mean, deviation);
            this.delays.clear();
        }
    }
}
