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

@CheckManifest(name = "AutoClicker", type = "B", description = "Detects bursts of clicks within a few ticks.",
        threshold = 10)
public final class AutoClickerB extends Check implements PacketCheck {

    // Clicks per recent tick, newest last. A tick that involved mining is stored as -1.
    private final Deque<Integer> window = new ArrayDeque<>();

    private int clicks;
    private boolean digging, dugThisTick;

    public AutoClickerB(final PlayerData data) {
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
            final ConfigManager config = AntiHaxerman.get(ConfigManager.class);
            final boolean double_ = config.isDetectDoubleClick();

            // Double click detection looks at one tick, triple click detection at a few.
            final int size = double_ ? 1 : config.getAutoClickerWindow();
            final int needed = double_ ? 2 : 3;

            // Mining swings the arm on its own, so those ticks are skipped.
            this.window.addLast(this.digging || this.dugThisTick ? -1 : this.clicks);
            while (this.window.size() > size) this.window.removeFirst();

            if (this.window.size() == size && !this.window.contains(-1)
                    && this.window.stream().mapToInt(Integer::intValue).sum() >= needed) {
                this.fail("Clicks in %s tick(s): %s", size, this.window.stream().mapToInt(Integer::intValue).sum());

                // One burst should count once.
                this.window.clear();
            }

            this.clicks = 0;
            this.dugThisTick = false;
        }
    }
}
