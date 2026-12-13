package me.tecnio.ahm.check.type;

import org.bukkit.entity.Entity;

/**
 * Runs on the main thread, with the server's current positions.
 */
public interface AttackCheck {

    void handleAttack(final Entity target);
}
