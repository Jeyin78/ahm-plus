package me.tecnio.ahm.check.impl.hitbox;

import ac.artemis.packet.spigot.wrappers.GPacket;
import ac.artemis.packet.wrapper.client.PacketPlayClientFlying;
import cc.ghast.packet.wrapper.mc.PlayerEnums;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientUseEntity;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PacketCheck;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.exempt.ExemptType;

/**
 * Lagrange holds the player's packets back and releases them all at once while hitting. This
 * looks for a silent gap, then a burst of movement packets that covers real distance, with an
 * attack inside the burst.
 */
@CheckManifest(name = "Hitbox", type = "C", description = "Detects packet delaying around attacks (Lagrange).",
        threshold = 5)
public final class HitboxC extends Check implements PacketCheck {

    private long lastFlying, burstStart;
    private int burstCount;
    private double displacement;
    private boolean active, attacked;

    public HitboxC(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final GPacket packet) {
        final ConfigManager config = AntiHaxerman.get(ConfigManager.class);
        final long now = System.currentTimeMillis();

        if (packet instanceof PacketPlayClientFlying) {
            // A long silence followed by packets starts a possible burst.
            if (this.lastFlying != 0L && now - this.lastFlying >= config.getLagGapMs()) {
                this.active = true;
                this.attacked = false;
                this.burstStart = now;
                this.burstCount = 0;
                this.displacement = 0.0D;
            }

            this.lastFlying = now;

            if (this.active) {
                if (now - this.burstStart > config.getLagWindowMs()) {
                    this.active = false;
                } else {
                    ++this.burstCount;
                    this.displacement += data.getPositionTracker().getDeltaXZ();
                    evaluate(config);
                }
            }
        } else if (packet instanceof GPacketPlayClientUseEntity
                && ((GPacketPlayClientUseEntity) packet).getType() == PlayerEnums.UseType.ATTACK
                && this.active && now - this.burstStart <= config.getLagWindowMs()) {
            this.attacked = true;
            evaluate(config);
        }
    }

    private void evaluate(final ConfigManager config) {
        if (!this.attacked || this.burstCount < config.getLagBurst()
                || this.displacement < config.getLagDistance()) return;

        this.active = false;

        // Teleports and joining also release a burst of movement.
        if (this.isExempt(ExemptType.JOIN, ExemptType.TELEPORT, ExemptType.TELEPORTED_RECENTLY)
                || System.currentTimeMillis() - data.getPositionTracker().getLastTeleportTime()
                < config.getTeleportExemptMs()) return;

        this.fail("Packets: %s Moved: %.2f", this.burstCount, this.displacement);
    }
}
