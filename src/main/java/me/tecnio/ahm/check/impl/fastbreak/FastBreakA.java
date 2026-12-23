package me.tecnio.ahm.check.impl.fastbreak;

import ac.artemis.packet.spigot.wrappers.GPacket;
import ac.artemis.packet.wrapper.client.PacketPlayClientFlying;
import cc.ghast.packet.wrapper.packet.play.client.GPacketPlayClientBlockDig;
import me.tecnio.ahm.check.Check;
import me.tecnio.ahm.check.api.annotations.CheckManifest;
import me.tecnio.ahm.check.type.PacketCheck;
import me.tecnio.ahm.data.PlayerData;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Bukkit;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

@CheckManifest(name = "FastBreak", type = "A", description = "Detects breaking blocks too quickly.",
        threshold = 10, maxBuffer = 3)
public final class FastBreakA extends Check implements PacketCheck {

    // Share of the normal break progress a player must reach.
    private static final double REQUIRED = 0.85D;

    // The server's own break speed formula, reached by reflection so the plugin needs no server jar.
    private static final boolean AVAILABLE;
    private static Method GET_WORLD_HANDLE, GET_PLAYER_HANDLE, GET_TYPE, GET_BLOCK, GET_DAMAGE;
    private static Constructor<?> POSITION;

    private static boolean LEGACY;

    static {
        boolean available;

        try {
            final String version = Bukkit.getServer().getClass().getPackage().getName().split("\\.")[3];
            final String craft = "org.bukkit.craftbukkit." + version + ".";
            final String nms = "net.minecraft.server." + version + ".";

            final Class<?> world = Class.forName(nms + "World");
            final Class<?> human = Class.forName(nms + "EntityHuman");

            GET_WORLD_HANDLE = Class.forName(craft + "CraftWorld").getMethod("getHandle");
            GET_PLAYER_HANDLE = Class.forName(craft + "entity.CraftPlayer").getMethod("getHandle");

            Class<?> position = null;

            try {
                position = Class.forName(nms + "BlockPosition");
            } catch (final ClassNotFoundException e) {
                // 1.7.10 has no block positions: its methods take three ints instead.
            }

            if (position != null) {
                POSITION = position.getConstructor(int.class, int.class, int.class);
                GET_TYPE = world.getMethod("getType", position);
                GET_BLOCK = Class.forName(nms + "IBlockData").getMethod("getBlock");
                GET_DAMAGE = Class.forName(nms + "Block").getMethod("getDamage", human, world, position);
            } else {
                LEGACY = true;
                GET_TYPE = world.getMethod("getType", int.class, int.class, int.class);
                GET_DAMAGE = Class.forName(nms + "Block")
                        .getMethod("getDamage", human, world, int.class, int.class, int.class);
            }

            available = true;
        } catch (final ReflectiveOperationException | RuntimeException e) {
            // Another server version: the check stays quiet instead of failing.
            available = false;
        }

        AVAILABLE = available;
    }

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

        if (!AVAILABLE) return 0.0D;

        try {
            final Object world = GET_WORLD_HANDLE.invoke(data.getPlayer().getWorld());
            final Object human = GET_PLAYER_HANDLE.invoke(data.getPlayer());

            if (LEGACY) {
                final Object block = GET_TYPE.invoke(world, x, y, z);

                return (float) GET_DAMAGE.invoke(block, human, world, x, y, z);
            }

            final Object position = POSITION.newInstance(x, y, z);
            final Object block = GET_BLOCK.invoke(GET_TYPE.invoke(world, position));

            return (float) GET_DAMAGE.invoke(block, human, world, position);
        } catch (final ReflectiveOperationException e) {
            return 0.0D;
        }
    }

    private boolean isSameBlock(final Location first, final Location second) {
        return first.getBlockX() == second.getBlockX()
                && first.getBlockY() == second.getBlockY()
                && first.getBlockZ() == second.getBlockZ();
    }
}
