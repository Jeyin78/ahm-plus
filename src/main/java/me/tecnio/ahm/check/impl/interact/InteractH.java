package me.tecnio.ahm.check.impl.interact;

import ac.artemis.packet.spigot.wrappers.GPacket;
import ac.artemis.packet.wrapper.client.PacketPlayClientFlying;
import cc.ghast.packet.wrapper.mc.PlayerEnums;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientEntityAction;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PacketCheck;
import me.tecnio.ahm.data.PlayerData;

/**
 * A MoreKB module sends extra sprint packets around a hit, so the server counts the player as
 * sprinting and gives more knockback. The real client changes its sprint state at most once a
 * tick, so two sprint packets between movement packets cannot come from it.
 */
@CheckManifest(name = "Interact", type = "H", description = "Detects packet-based MoreKB (sprint resets).",
        threshold = 5)
public final class InteractH extends Check implements PacketCheck {

    private int toggles;

    public InteractH(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final GPacket packet) {
        if (packet instanceof PacketPlayClientFlying) {
            this.toggles = 0;
        } else if (packet instanceof GPacketPlayClientEntityAction) {
            final PlayerEnums.PlayerAction action = ((GPacketPlayClientEntityAction) packet).getAction();

            if (action != PlayerEnums.PlayerAction.START_SPRINTING
                    && action != PlayerEnums.PlayerAction.STOP_SPRINTING) return;

            // Flagged once per tick, when the second packet arrives.
            if (++this.toggles == 2) {
                this.fail("Sprint packets in one tick: %s", this.toggles);
            }
        }
    }
}
