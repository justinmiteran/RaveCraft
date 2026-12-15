package com.ravecraft.mod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Opens a mixer table's screen on the client. */
@FunctionalInterface
public interface MixerScreens {
	/**
	 * Opens the screen of the table the mixer block at {@code pos} belongs to.
	 *
	 * @param pos the block clicked
	 * @param title the screen's title
	 */
	void open(BlockPos pos, Component title);
}
