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

@CheckManifest(name = "AutoClicker", type = "B", description = "Detects several clicks in one tick.",
        threshold = 10, maxBuffer = 5)
public final class AutoClickerB extends Check implements PacketCheck {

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
            final int needed = AntiHaxerman.get(ConfigManager.class).isDetectDoubleClick() ? 2 : 3;

            // Mining swings the arm on its own, so those ticks are skipped.
            if (!this.digging && !this.dugThisTick && this.clicks >= needed) {
                if (buffer.increase() > 1) {
                    this.fail("Clicks in one tick: %s", this.clicks);
                }
            } else if (this.clicks > 0) {
                buffer.decreaseBy(0.05D);
            }

            this.clicks = 0;
            this.dugThisTick = false;
        }
    }
}
