package me.tecnio.ahm.check.impl.hitbox;

import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.AttackCheck;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.data.PlayerDataManager;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

@CheckManifest(name = "Hitbox", type = "B", description = "Flags hits from too far away, without lag compensation.",
        threshold = 10)
public final class HitboxB extends Check implements AttackCheck {

    public HitboxB(final PlayerData data) {
        super(data);
    }

    @Override
    public void handleAttack(final Entity target) {
        final Player player = data.getPlayer();

        // Only players: large mobs have hitboxes this simple measurement does not fit.
        if (!(target instanceof Player) || player.getGameMode() == GameMode.CREATIVE) return;

        // Neither the attacker nor the target may have teleported recently.
        final long window = AntiHaxerman.get(ConfigManager.class).getTeleportExemptMs();
        final long now = System.currentTimeMillis();

        if (now - data.getPositionTracker().getLastTeleportTime() < window) return;

        final PlayerData victim = AntiHaxerman.get(PlayerDataManager.class).get(target.getUniqueId());

        if (victim != null && now - victim.getPositionTracker().getLastTeleportTime() < window) return;

        final Location eye = player.getEyeLocation();
        final Location feet = target.getLocation();

        if (!eye.getWorld().equals(feet.getWorld())) return;

        // Distance from the eyes to the nearest point of the target's 0.6 by 1.8 hitbox.
        final double x = Math.max(0.0D, Math.abs(eye.getX() - feet.getX()) - 0.3D);
        final double y = Math.max(0.0D, Math.max(feet.getY() - eye.getY(), eye.getY() - (feet.getY() + 1.8D)));
        final double z = Math.max(0.0D, Math.abs(eye.getZ() - feet.getZ()) - 0.3D);

        final double distance = Math.sqrt(x * x + y * y + z * z);
        final double max = AntiHaxerman.get(ConfigManager.class).getMaxReach();

        if (distance > max) {
            this.fail("Distance: %.2f Max: %.2f", distance, max);
        }
    }
}
