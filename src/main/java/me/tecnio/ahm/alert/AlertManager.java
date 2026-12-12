package me.tecnio.ahm.alert;

import lombok.Getter;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.alert.alert.AlertHandler;
import me.tecnio.ahm.alert.alert.AlertHandlerFactory;
import me.tecnio.ahm.alert.punish.PunishmentHandler;
import me.tecnio.ahm.alert.punish.PunishmentHandlerFactory;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.data.PlayerData;

import java.util.HashSet;
import java.util.Set;

public class AlertManager {

    @Getter
    private final Set<PlayerData> players = new HashSet<>();

    private final AlertHandler alertHandler = new AlertHandlerFactory().build();
    private final PunishmentHandler punishmentHandler = new PunishmentHandlerFactory()
            .setTesting(AntiHaxerman.TEST_MODE)
            .build();

    public boolean toggleAlerts(final PlayerData data) {
        return this.players.contains(data)
                ? !this.players.remove(data)
                : this.players.add(data);
    }

    public void handleAlert(final Check check, final String debug) {
        this.alertHandler.handle(this.players, AntiHaxerman.get(ConfigManager.class).getAlertFormat(), check, debug);
    }

    public void handlePunishment(final Check check) {
        this.punishmentHandler.punish(check);
    }
}
