package me.tecnio.ahm.listener.bukkit;

import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.type.BreakCheck;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.data.PlayerDataManager;
import org.bukkit.GameMode;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;

public final class BreakListener implements Listener {

    // Lowest priority so bed plugins have not removed the block yet.
    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreak(final BlockBreakEvent event) {
        if (event.getPlayer().getGameMode() == GameMode.CREATIVE) return;

        final PlayerData data = AntiHaxerman.get(PlayerDataManager.class).get(event.getPlayer().getUniqueId());
        if (data == null) return;

        for (final Check check : data.getChecks()) {
            if (check instanceof BreakCheck && check.isEnabled()) {
                ((BreakCheck) check).handleBreak(event.getBlock());
            }
        }
    }
}
