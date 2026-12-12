package me.tecnio.ahm.check.impl.aura;

import ac.artemis.packet.spigot.wrappers.GPacket;
import ac.artemis.packet.wrapper.client.PacketPlayClientFlying;
import cc.ghast.packet.wrapper.mc.PlayerEnums;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientUseEntity;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PacketCheck;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.util.player.TrackerEntity;
import me.tecnio.ahm.util.world.BlockUtil;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.util.Vector;

@CheckManifest(name = "Aura", type = "D", description = "Ray traces for attacks through blocks.",
        threshold = 10, maxBuffer = 5)
public final class AuraD extends Check implements PacketCheck {

    // Height and sideways offsets of the points tested on the target.
    private static final double[][] POINTS = {
            {0.0D, 0.9D, 0.0D}, {0.0D, 1.7D, 0.0D}, {0.0D, 0.1D, 0.0D},
            {0.3D, 0.9D, 0.3D}, {-0.3D, 0.9D, 0.3D}, {0.3D, 0.9D, -0.3D}, {-0.3D, 0.9D, -0.3D},
            {0.3D, 1.7D, 0.3D}, {-0.3D, 1.7D, 0.3D}, {0.3D, 1.7D, -0.3D}, {-0.3D, 1.7D, -0.3D}
    };

    private static final double STEP = 0.05D;

    private TrackerEntity target;

    public AuraD(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final GPacket packet) {
        if (packet instanceof GPacketPlayClientUseEntity) {
            final GPacketPlayClientUseEntity use = (GPacketPlayClientUseEntity) packet;

            if (use.getType() == PlayerEnums.UseType.ATTACK) {
                this.target = data.getEntityTracker().getTrackerMap().get(use.getEntityId());
            }
        } else if (packet instanceof PacketPlayClientFlying && this.target != null) {
            final TrackerEntity attacked = this.target;
            this.target = null;

            if (data.getPlayer().getGameMode() == GameMode.CREATIVE || data.getPlayer().isInsideVehicle()
                    || data.getPositionTracker().isTeleported()) return;

            final Location current = data.getPositionTracker().getLocation();
            final Location previous = data.getPositionTracker().getLastLocation();
            if (current == null || previous == null) return;

            // Any clear line from either tick's eye position counts as a legitimate hit.
            if (canSee(previous, attacked) || canSee(current, attacked)) {
                buffer.decreaseBy(0.25D);
            } else if (buffer.increase() > 2) {
                this.fail("Attacked with no line of sight");
            }
        }
    }

    private boolean canSee(final Location feet, final TrackerEntity entity) {
        final double eyeHeight = data.getActionTracker().isSneaking() ? 1.54D : 1.62D;
        final Vector eye = new Vector(feet.getX(), feet.getY() + eyeHeight, feet.getZ());

        for (final double[] offset : POINTS) {
            final Vector point = new Vector(entity.getPosX() + offset[0], entity.getPosY() + offset[1],
                    entity.getPosZ() + offset[2]);

            if (isClear(feet, eye, point)) return true;
        }

        return false;
    }

    // Walks the ray in small steps. Only full opaque cubes block it, to stay lenient.
    private boolean isClear(final Location world, final Vector from, final Vector to) {
        final Vector step = to.clone().subtract(from);
        final double length = step.length();

        // Out of reach is the hitbox check's job.
        if (length > 8.0D) return true;

        final int steps = (int) (length / STEP);
        step.multiply(STEP / Math.max(length, STEP));

        final Vector point = from.clone();

        for (int i = 0; i < steps; i++) {
            point.add(step);

            final Block block = BlockUtil.getBlockAsync(
                    new Location(world.getWorld(), point.getX(), point.getY(), point.getZ()));

            if (block != null && block.getType().isOccluding()) return false;
        }

        return true;
    }
}
