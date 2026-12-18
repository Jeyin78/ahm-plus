package me.tecnio.ahm.check;

import me.tecnio.ahm.alert.LogManager;
import me.tecnio.ahm.check.type.TeleportSensitive;

import lombok.Getter;
import lombok.Setter;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.alert.AlertManager;
import me.tecnio.ahm.check.api.Buffer;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.api.enums.CheckState;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.data.PlayerData;
import me.tecnio.ahm.exempt.ExemptType;
import me.tecnio.ahm.util.string.ChatUtil;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

import java.util.List;

@Getter
public abstract class Check {

    protected final PlayerData data;
    protected final Player player;

    private final CheckManifest info;

    private final String name, type, description;
    private final CheckState state;
    private final int decay;

    protected final Buffer buffer;

    @Setter
    private int violations;

    public Check(final PlayerData data) {
        this.data = data;
        this.player = data.getPlayer();

        if (this.getClass().isAnnotationPresent(CheckManifest.class)) {
            this.info = this.getClass().getDeclaredAnnotation(CheckManifest.class);

            this.name = this.info.name();
            this.type = this.info.type();
            this.description = this.info.description();

            this.state = this.info.state();

            this.decay = this.info.decay();

            this.buffer = new Buffer(this.info.maxBuffer());
        } else {
            this.info = null;
            throw new IllegalStateException("CheckManifest has not been added to " + this.getClass().getName());
        }
    }

    // Read from the config each time so that /ahm reload applies to online players.
    public final boolean isPunishing() {
        return AntiHaxerman.get(ConfigManager.class).getPunishMap().get(getId());
    }

    public final boolean isSetback() {
        return AntiHaxerman.get(ConfigManager.class).getSetbackMap().get(getId());
    }

    public final List<String> getPunishments() {
        return AntiHaxerman.get(ConfigManager.class).getCommandsMap().get(getId());
    }

    public final int getMaxVl() {
        return AntiHaxerman.get(ConfigManager.class).getMaxViolationsMap().get(getId());
    }

    private String getId() {
        return this.name + "." + this.type;
    }

    // Timer, Velocity and Scaffold are deliberately not included.
    private boolean isMovement() {
        switch (this.name) {
            case "Flight":
            case "Speed":
            case "GroundSpoof":
            case "NoSlow":
                return true;

            case "Interact":
                // D is walking with a window open, E to G are on and in water.
                return this.type.compareTo("D") >= 0 && this.type.compareTo("G") <= 0;

            default:
                return false;
        }
    }

    public final boolean isEnabled() {
        return AntiHaxerman.get(ConfigManager.class).isEnabled(this.name + "." + this.type);
    }

    protected final void fail() {
        this.fail("No information.");
    }

    protected final void fail(final String debug) {
        // Movement checks ignore flags for a while after a teleport.
        if (isMovement() && !(this instanceof TeleportSensitive)
                && System.currentTimeMillis() - data.getPositionTracker().getLastTeleportTime()
                < AntiHaxerman.get(ConfigManager.class).getTeleportExemptMs()) return;

        final AlertManager alertManager = AntiHaxerman.get(AlertManager.class);

        alertManager.handleAlert(this, debug);

        AntiHaxerman.get(LogManager.class).record(data.getPlayer().getName(), this.name + this.type);

        if (this.isSetback()) data.getSetbackTracker().setback();

        if (++this.violations >= this.getMaxVl()) {
           alertManager.handlePunishment(this);

            AntiHaxerman.get(LogManager.class).recordPunishment(data.getPlayer().getName());
        }
    }

    protected final void fail(final String debug, final Object... params) {
        this.fail(String.format(debug, params));
    }

    protected final boolean isExempt(final ExemptType... exemptTypes) {
        return data.getExemptTracker().isExempt(exemptTypes);
    }

    protected final void debug(final Object object, final Object... objects) {
        data.getPlayer().sendMessage(ChatUtil.translate(
                String.format("&6AntiHaxerman Debug &8> " + ChatColor.WHITE + object.toString(), objects)));
    }
}
