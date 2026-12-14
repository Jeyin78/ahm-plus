package me.tecnio.ahm.check.impl.interact;

import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.data.PlayerData;
import org.bukkit.Location;

// Upward only: sinking and diving in can legitimately be fast.
@CheckManifest(name = "Interact", type = "G", description = "Limits upward speed in water.",
        threshold = 10)
public final class InteractG extends WaterCheck {

    public InteractG(final PlayerData data) {
        super(data);
    }

    @Override
    int graceTicks() {
        return AntiHaxerman.get(ConfigManager.class).getWaterGraceG();
    }

    @Override
    void checkSpeed(final Location location) {
        final double max = AntiHaxerman.get(ConfigManager.class).getMaxWaterVertical();
        final double speed = data.getPositionTracker().getDeltaY();

        // Climbing out at a ledge gives a normal boost upwards.
        if (speed > max && !isNearSolid(location)) {
            if (buffer.increase() > AntiHaxerman.get(ConfigManager.class).getWaterBufferG()) {
                this.fail("Speed: %.3f Max: %.3f", speed, max);
                buffer.reset();
            }
        } else {
            buffer.decreaseBy(0.1D);
        }
    }
}
