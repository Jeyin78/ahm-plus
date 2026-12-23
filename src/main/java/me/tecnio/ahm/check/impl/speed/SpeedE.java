package me.tecnio.ahm.check.impl.speed;

import me.tecnio.ahm.util.Compat;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PositionCheck;
import me.tecnio.ahm.check.type.TeleportSensitive;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.data.tracker.impl.PositionTracker;
import me.tecnio.ahm.exempt.ExemptType;
import me.tecnio.ahm.update.PositionUpdate;
import me.tecnio.ahm.util.player.PlayerUtil;
import org.bukkit.GameMode;
import org.bukkit.potion.PotionEffectType;

@CheckManifest(name = "Speed", type = "E", description = "Detects moving too fast right after a teleport.",
        threshold = 35)
public final class SpeedE extends Check implements PositionCheck, TeleportSensitive {

    public SpeedE(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final PositionUpdate update) {
        final GameMode mode = data.getPlayer().getGameMode();

        final boolean exempt = mode == GameMode.CREATIVE || Compat.isSpectator(mode)
                || data.getVelocityTracker().getTicksSinceVelocity() < 20
                || data.getVelocityTracker().getTicksSinceExplosion() < 20
                || this.isExempt(ExemptType.VEHICLE, ExemptType.PISTON, ExemptType.BOAT, ExemptType.FLIGHT,
                        ExemptType.JOIN, ExemptType.TELEPORT, ExemptType.STEP, ExemptType.CHUNK);

        if (exempt) {
            buffer.decreaseBy(0.05D);
            return;
        }

        final PositionTracker position = data.getPositionTracker();

        final int clientTicks = position.getTicksSinceTeleport().getDelta();
        final int serverTicks = position.getTicksSinceServerPosition().getDelta();

        final boolean teleporting = serverTicks > 0 && serverTicks < 20
                && clientTicks > 0 && clientTicks <= 3;

        if (!teleporting) {
            buffer.decreaseBy(0.015D);
            return;
        }

        final double deltaXZ = position.getDeltaXZ();
        final double limit = testLimit();

        if (deltaXZ > limit) {
            // fail() also sets the player back when setback is enabled for this check.
            if (buffer.increase() > 2) {
                this.fail("xz=%.4f limit=%.4f client=%d server=%d", deltaXZ, limit, clientTicks, serverTicks);
            }
        } else {
            buffer.decreaseBy(0.01D);
        }
    }

    private double testLimit() {
        final double baseSpeed = PlayerUtil.getAttributeSpeed(data, true);

        double limit = Math.max(baseSpeed, 0.2873D) * 2.35D;
        limit += data.getAttributeTracker().getPotionLevel(PotionEffectType.SPEED) * 0.085D;

        return limit;
    }
}
