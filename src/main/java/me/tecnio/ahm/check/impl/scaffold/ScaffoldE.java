package me.tecnio.ahm.check.impl.scaffold;

import ac.artemis.packet.spigot.wrappers.GPacket;
import ac.artemis.packet.wrapper.client.PacketPlayClientFlying;
import cc.ghast.packet.wrapper.bukkit.BlockPosition;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientBlockPlace;
import me.tecnio.ahm.AntiHaxerman;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PacketCheck;
import me.tecnio.ahm.config.ConfigManager;
import me.tecnio.ahm.data.PlayerData;

import java.util.HashMap;
import java.util.Map;

@CheckManifest(name = "Scaffold", type = "E", description = "Limits how fast blocks are bridged.",
        threshold = 10)
public final class ScaffoldE extends Check implements PacketCheck {

    // Position of each recently placed block, with the tick it was placed on.
    private final Map<String, Integer> recent = new HashMap<>();
    private int tick;

    public ScaffoldE(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final GPacket packet) {
        if (packet instanceof PacketPlayClientFlying) {
            ++this.tick;
            this.recent.values().removeIf(placed -> this.tick - placed >= 20);
        } else if (packet instanceof GPacketPlayClientBlockPlace) {
            final GPacketPlayClientBlockPlace place = (GPacketPlayClientBlockPlace) packet;

            if (!place.getDirection().isPresent() || !data.getPlayer().getItemInHand().getType().isBlock()) return;

            final BlockPosition against = place.getPosition();
            int x = against.getX(), y = against.getY(), z = against.getZ();

            // Move from the clicked block to the one being created.
            switch (place.getDirection().get().ordinal()) {
                case 0: y--; break;
                case 1: y++; break;
                case 2: z--; break;
                case 3: z++; break;
                case 4: x--; break;
                case 5: x++; break;
                default: return;
            }

            // Only blocks below the feet count. Repeat clicks on one spot count once.
            if (y >= data.getPositionTracker().getY()) return;

            this.recent.putIfAbsent(x + "," + y + "," + z, this.tick);

            final int max = AntiHaxerman.get(ConfigManager.class).getMaxBridgeBlocksPerSecond();

            if (this.recent.size() > max) {
                this.fail("Blocks per second: %s Max: %s", this.recent.size(), max);
                this.recent.clear();
            }
        }
    }
}
