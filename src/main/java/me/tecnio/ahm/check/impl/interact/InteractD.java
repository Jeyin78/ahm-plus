package me.tecnio.ahm.check.impl.interact;

import ac.artemis.packet.spigot.wrappers.GPacket;
import ac.artemis.packet.wrapper.client.PacketPlayClientFlying;
import cc.ghast.packet.wrapper.mc.PlayerEnums;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientClientCommand;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientWindowClick;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientWindowClose;
import cc.ghast.packet.wrapper.packet.play.server.GPacketPlayServerWindowClose;
import cc.ghast.packet.wrapper.packet.play.server.GPacketPlayServerWindowOpen;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PacketCheck;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.data.tracker.impl.PositionTracker;
import me.tecnio.ahm.exempt.ExemptType;

@CheckManifest(name = "Interact", type = "D", description = "Detects walking with an inventory or GUI open.",
        threshold = 10)
public final class InteractD extends Check implements PacketCheck {

    // Ticks allowed for momentum to wear off after a window opens.
    private static final int GRACE = 10;
    private static final double MAX = 0.1D;

    private boolean open, clicked;
    private double clickBuffer;
    private int ticks;

    public InteractD(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final GPacket packet) {
        // Some clients hide that the inventory is open, but they still have to send clicks.
        if (packet instanceof GPacketPlayClientWindowClick) {
            this.clicked = true;
        } else if (packet instanceof PacketPlayClientFlying && this.clicked) {
            this.clicked = false;
            checkClick();
        }

        if (packet instanceof GPacketPlayClientClientCommand) {
            if (((GPacketPlayClientClientCommand) packet).getCommand()
                    == PlayerEnums.ClientCommand.OPEN_INVENTORY_ACHIEVEMENT) {
                opened();
            }
        } else if (packet instanceof GPacketPlayClientWindowClick || packet instanceof GPacketPlayServerWindowOpen) {
            opened();
        } else if (packet instanceof GPacketPlayClientWindowClose || packet instanceof GPacketPlayServerWindowClose) {
            this.open = false;
        } else if (packet instanceof PacketPlayClientFlying && this.open) {
            if (data.getPositionTracker().isTeleported()) {
                this.open = false;
                return;
            }

            if (++this.ticks > GRACE) check();
        }
    }

    private void checkClick() {
        final PositionTracker position = data.getPositionTracker();
        final double speed = position.getDeltaXZ(), last = position.getLastDeltaXZ();

        // A player who has just opened a window slows sharply. Holding speed means keys are pressed.
        final boolean walking = speed > 0.15D && last > 0.15D && speed > last * 0.9D;

        if (walking && !isExemptFromMovement()) {
            if (++this.clickBuffer > 2.0D) {
                this.fail("Clicked while walking, xz=%.3f", speed);
                this.clickBuffer = 0.0D;
            }
        } else {
            this.clickBuffer = Math.max(0.0D, this.clickBuffer - 0.5D);
        }
    }

    private boolean isExemptFromMovement() {
        final PositionTracker position = data.getPositionTracker();

        return !position.isOnGround() || !position.isLastOnGround()
                || data.getVelocityTracker().getTicksSinceVelocity() < 20
                || data.getVelocityTracker().getTicksSinceExplosion() < 20
                || this.isExempt(ExemptType.JOIN, ExemptType.TELEPORTED_RECENTLY, ExemptType.FLIGHT,
                        ExemptType.VEHICLE, ExemptType.PISTON, ExemptType.ICE, ExemptType.SLIME, ExemptType.CHUNK);
    }

    private void opened() {
        if (!this.open) {
            this.open = true;
            this.ticks = 0;
        }
    }

    private void check() {
        final PositionTracker position = data.getPositionTracker();

        // A player with a window open cannot press movement keys, so after the grace
        // period they should be at a standstill, whatever their speed effects are.
        if (!isExemptFromMovement() && position.getDeltaXZ() > MAX) {
            if (buffer.increase() > 5) {
                this.fail("xz=%.3f ticks=%s", position.getDeltaXZ(), this.ticks);
                buffer.reset();
            }
        } else {
            buffer.decreaseBy(0.5D);
        }
    }
}
