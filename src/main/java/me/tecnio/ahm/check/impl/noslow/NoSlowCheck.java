package me.tecnio.ahm.check.impl.noslow;

import ac.artemis.packet.spigot.wrappers.GPacket;
import ac.artemis.packet.wrapper.client.PacketPlayClientFlying;
import cc.ghast.packet.wrapper.mc.PlayerEnums;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientBlockDig;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientBlockPlace;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.type.PacketCheck;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.data.tracker.impl.PositionTracker;
import me.tecnio.ahm.exempt.ExemptType;
import me.tecnio.ahm.util.player.PlayerUtil;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * Using an item slows walking to a fifth. This flags players who keep their normal pace.
 */
abstract class NoSlowCheck extends Check implements PacketCheck {

    // Ticks allowed for existing momentum to wear off.
    private static final int GRACE = 6;
    // Normal walking is about 0.216 per tick, slowed walking under 0.07.
    private static final double LIMIT = 0.15D;

    private Material using;
    private long lastDrop;
    private int ticks;

    NoSlowCheck(final PlayerData data) {
        super(data);
    }

    /** Whether right-clicking with this item starts using it. */
    abstract boolean startsUsing(ItemStack item);

    /** Whether dropping an item exempts the player for one second. */
    boolean exemptsDrop() {
        return false;
    }

    /** How long the use can last before the game ends it. */
    abstract int maxUseTicks();

    @Override
    public void handle(final GPacket packet) {
        if (packet instanceof GPacketPlayClientBlockPlace) {
            // No direction means "use the held item".
            if (((GPacketPlayClientBlockPlace) packet).getDirection().isPresent()) return;

            final ItemStack item = data.getPlayer().getItemInHand();

            if (item != null && startsUsing(item)) {
                this.using = item.getType();
                this.ticks = 0;
            }
        } else if (packet instanceof GPacketPlayClientBlockDig) {
            final PlayerEnums.DigType type = ((GPacketPlayClientBlockDig) packet).getType();

            if (type == PlayerEnums.DigType.RELEASE_USE_ITEM) {
                this.using = null;
            } else if (type == PlayerEnums.DigType.DROP_ITEM || type == PlayerEnums.DigType.DROP_ALL_ITEMS) {
                this.lastDrop = System.currentTimeMillis();
            }
        } else if (packet instanceof PacketPlayClientFlying && this.using != null) {
            final ItemStack held = data.getPlayer().getItemInHand();

            if (held == null || held.getType() != this.using || ++this.ticks > maxUseTicks()) {
                this.using = null;
                return;
            }

            if (this.ticks > GRACE) check();
        }
    }

    private void check() {
        final PositionTracker position = data.getPositionTracker();

        // Jumping, ice and knockback keep momentum, so only judge plain walking.
        final boolean dropped = exemptsDrop() && System.currentTimeMillis() - this.lastDrop < 1000L;

        final boolean exempt = dropped || !position.isOnGround() || !position.isLastOnGround()
                || data.getVelocityTracker().getTicksSinceVelocity() < 20
                || data.getVelocityTracker().getTicksSinceExplosion() < 20
                || this.isExempt(ExemptType.JOIN, ExemptType.TELEPORTED_RECENTLY, ExemptType.FLIGHT,
                        ExemptType.VEHICLE, ExemptType.PISTON, ExemptType.ICE, ExemptType.SLIME, ExemptType.CHUNK);

        // Speed effects raise the limit.
        final double max = LIMIT * Math.max(1.0D, PlayerUtil.getAttributeSpeed(data, false) / 0.1D);

        if (!exempt && position.getDeltaXZ() > max) {
            if (buffer.increase() > 5) {
                this.fail("xz=%.3f max=%.3f ticks=%s", position.getDeltaXZ(), max, this.ticks);
                buffer.reset();
            }
        } else {
            buffer.decreaseBy(0.5D);
        }
    }

    final boolean isCreative() {
        return data.getPlayer().getGameMode() == GameMode.CREATIVE;
    }
}
