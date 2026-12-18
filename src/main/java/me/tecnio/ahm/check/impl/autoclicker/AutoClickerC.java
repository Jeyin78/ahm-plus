package me.tecnio.ahm.check.impl.autoclicker;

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

/**
 * Holding right click places a block every 4 ticks. FastPlace shortens that delay, so the gaps
 * between placements become both short and steady, which hand clicking rarely is.
 */
@CheckManifest(name = "AutoClicker", type = "C", description = "Detects placing blocks faster than holding right click.",
        threshold = 10)
public final class AutoClickerC extends Check implements PacketCheck {

    private final Deque<Integer> gaps = new ArrayDeque<>();

    private int tick, lastPlace = -1;

    public AutoClickerC(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final GPacket packet) {
        if (packet instanceof PacketPlayClientFlying) {
            ++this.tick;
        } else if (packet instanceof GPacketPlayClientBlockPlace) {
            final GPacketPlayClientBlockPlace place = (GPacketPlayClientBlockPlace) packet;

            if (!place.getDirection().isPresent() || !data.getPlayer().getItemInHand().getType().isBlock()) return;

            if (this.lastPlace >= 0) {
                final ConfigManager config = AntiHaxerman.get(ConfigManager.class);
                final int gap = this.tick - this.lastPlace;

                // A long pause starts a new run.
                if (gap > 10) this.gaps.clear();
                else this.gaps.addLast(gap);

                while (this.gaps.size() > config.getFastPlaceSamples()) this.gaps.removeFirst();

                if (this.gaps.size() == config.getFastPlaceSamples()) evaluate(config.getFastPlaceInterval());
            }

            this.lastPlace = this.tick;
        }
    }

    private void evaluate(final int minInterval) {
        int min = Integer.MAX_VALUE, max = 0;

        for (final int gap : this.gaps) {
            min = Math.min(min, gap);
            max = Math.max(max, gap);
        }

        // Every gap is under the vanilla delay, and they barely vary.
        if (max < minInterval && max - min <= 1) {
            this.fail("Gaps: %s Vanilla: %s", this.gaps, minInterval);
            this.gaps.clear();
        }
    }
}
