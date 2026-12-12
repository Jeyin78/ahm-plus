package me.tecnio.ahm.check.type;

import org.bukkit.block.Block;

/**
 * Runs on the main thread, before the block is removed.
 */
public interface BreakCheck {

    void handleBreak(final Block block);
}
