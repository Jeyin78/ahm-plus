package me.tecnio.ahm.listener.bukkit;

import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.type.AttackCheck;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.data.PlayerDataManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

public final class AttackListener implements Listener {

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAttack(final EntityDamageByEntityEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (!(event.getDamager() instanceof Player)) return;

        final PlayerData data = AntiHaxerman.get(PlayerDataManager.class).get(event.getDamager().getUniqueId());
        if (data == null) return;

        for (final Check check : data.getChecks()) {
            if (check instanceof AttackCheck && check.isEnabled()) {
                ((AttackCheck) check).handleAttack(event.getEntity());
            }
        }
    }
}
