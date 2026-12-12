package me.tecnio.ahm.listener.network;

import ac.artemis.packet.PacketGenerator;
import ac.artemis.packet.PacketManager;
import ac.artemis.packet.protocol.ProtocolVersion;
import ac.artemis.packet.spigot.protocol.generator.ProtocolGeneratorDirect;
import ac.artemis.packet.wrapper.server.PacketPlayServerChunkLoad;
import ac.artemis.packet.wrapper.server.PacketPlayServerChunkLoadBulk;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Artemis calls array() on a direct buffer when it reads chunk packets, which throws.
 * No check uses those packets, so they are unregistered and pass through unread.
 */
public final class PacketPatch {

    private PacketPatch() {
    }

    public static void skipChunkPackets(final Logger logger) {
        int patched = 0;

        try {
            final Field field = ProtocolGeneratorDirect.class.getDeclaredField("translationMap");
            field.setAccessible(true);

            for (final ProtocolVersion version : ProtocolVersion.values()) {
                final PacketGenerator generator = PacketManager.getApi().getGenerator(version);

                if (!(generator instanceof ProtocolGeneratorDirect)) continue;

                final Map<?, ?> translations = (Map<?, ?>) field.get(generator);

                translations.remove(PacketPlayServerChunkLoad.class);
                translations.remove(PacketPlayServerChunkLoadBulk.class);
                patched++;
            }
        } catch (final ReflectiveOperationException e) {
            logger.severe("Could not patch chunk packet reading: " + e);
            return;
        }

        logger.info("Chunk packet patch applied to " + patched + " protocol versions.");
    }
}
