package me.tecnio.ahm.check.impl.fastbreak;

import ac.artemis.packet.spigot.wrappers.GPacket;
import ac.artemis.packet.wrapper.client.PacketPlayClientFlying;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientBlockDig;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PacketCheck;
import me.tecnio.ahm.data.PlayerData;
import net.minecraft.server.v1_8_R3.BlockPosition;
import net.minecraft.server.v1_8_R3.World;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.craftbukkit.v1_8_R3.CraftWorld;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;

@CheckManifest(name = "FastBreak", type = "A", description = "Detects breaking blocks too quickly.",
        threshold = 10, maxBuffer = 3)
public final class FastBreakA extends Check implements PacketCheck {

    // Share of the normal break progress a player must reach.
    private static final double REQUIRED = 0.85D;

    private Location target;
    private double maxDamage;
    private int ticks;
    private long started;

    public FastBreakA(final PlayerData data) {
        super(data);
    }

    @Override
    public void handle(final GPacket packet) {
        if (packet instanceof PacketPlayClientFlying) {
            if (this.target != null) {
                ++this.ticks;
                this.maxDamage = Math.max(this.maxDamage, damagePerTick(this.target));
            }
        } else if (packet instanceof GPacketPlayClientBlockDig) {
            final GPacketPlayClientBlockDig dig = (GPacketPlayClientBlockDig) packet;

            switch (dig.getType()) {
                case START_DESTROY_BLOCK: {
                    final double damage = damagePerTick(dig.getLocation());

                    // Instant breaks never send a stop packet.
                    this.target = damage > 0.0D && damage < 1.0D ? dig.getLocation() : null;
                    this.maxDamage = damage;
                    this.ticks = 0;
                    this.started = System.currentTimeMillis();
                    break;
                }

                case ABORT_DESTROY_BLOCK: {
                    this.target = null;
                    break;
                }

                case STOP_DESTROY_BLOCK: {
                    if (this.target == null || !isSameBlock(this.target, dig.getLocation())) break;

                    this.maxDamage = Math.max(this.maxDamage, damagePerTick(this.target));

                    // Newer clients skip idle movement packets, so also allow for real time.
                    final long elapsed = (System.currentTimeMillis() - this.started) / 50L;
                    final double progress = this.maxDamage * (Math.max(this.ticks, elapsed) + 1);

                    if (progress < REQUIRED) {
                        if (buffer.increase() > 1) {
                            this.fail("Progress: %.2f Ticks: %s", progress, this.ticks);
                        }
                    } else {
                        buffer.decreaseBy(0.25D);
                    }

                    this.target = null;
                    break;
                }

                default:
                    break;
            }
        }
    }

    // Uses the server's own formula: tool, enchantments, haste, water and airborne.
    private double damagePerTick(final Location location) {
        if (data.getPlayer().getGameMode() == GameMode.CREATIVE) return 0.0D;

        final int x = location.getBlockX(), y = location.getBlockY(), z = location.getBlockZ();
        if (!data.getPlayer().getWorld().isChunkLoaded(x >> 4, z >> 4)) return 0.0D;

        final World world = ((CraftWorld) data.getPlayer().getWorld()).getHandle();
        final BlockPosition position = new BlockPosition(x, y, z);

        return world.getType(position).getBlock()
                .getDamage(((CraftPlayer) data.getPlayer()).getHandle(), world, position);
    }

    private boolean isSameBlock(final Location first, final Location second) {
        return first.getBlockX() == second.getBlockX()
                && first.getBlockY() == second.getBlockY()
                && first.getBlockZ() == second.getBlockZ();
    }
}
