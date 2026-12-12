package me.tecnio.ahm.data.tracker.impl;

import ac.artemis.packet.spigot.wrappers.GPacket;
import ac.artemis.packet.wrapper.client.PacketPlayClientFlying;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.data.tracker.Tracker;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;

/**
 * Remembers the last trusted ground position and sends the player back to it.
 */
public final class SetbackTracker extends Tracker {

    // How long after a flag the trusted position stays frozen.
    private static final long FREEZE_MS = 1000L;
    private static final long COOLDOWN_MS = 500L;

    private volatile Location safeLocation;
    private volatile long lastFlag, lastSetback;

    public SetbackTracker(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final GPacket packet) {
    }

    // Runs after the checks, so a position that just flagged is never trusted.
    @Override
    public void handlePost(final GPacket packet) {
        if (!(packet instanceof PacketPlayClientFlying)) return;

        final PositionTracker position = data.getPositionTracker();
        final Location current = position.getLocation();

        if (current == null) return;

        // Server teleports (pearls, commands, other plugins) move the trusted position.
        if (position.isTeleported()) {
            this.safeLocation = current.clone();
            return;
        }

        if (System.currentTimeMillis() - this.lastFlag < FREEZE_MS) return;

        if (position.isOnGround() && position.isServerGround()) {
            this.safeLocation = current.clone();
        }
    }

    public void setback() {
        final long now = System.currentTimeMillis();
        this.lastFlag = now;

        if (now - this.lastSetback < COOLDOWN_MS) return;
        this.lastSetback = now;

        final Location target = this.safeLocation;
        if (target == null) return;

        Bukkit.getScheduler().runTask(AntiHaxerman.get().getPlugin(), () -> {
            final Player player = data.getPlayer();

            if (!player.isOnline() || player.isDead() || player.isInsideVehicle()) return;
            if (!player.getWorld().equals(target.getWorld())) return;

            final Location destination = target.clone();
            destination.setYaw(player.getLocation().getYaw());
            destination.setPitch(player.getLocation().getPitch());

            player.setFallDistance(0.0F);
            player.teleport(destination, PlayerTeleportEvent.TeleportCause.PLUGIN);
        });
    }
}
