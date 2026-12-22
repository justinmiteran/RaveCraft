package com.ravecraft.mod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Opens a system processor's screen on the client. */
@FunctionalInterface
public interface ProcessorScreens {
	/**
	 * Opens the screen of the processor at {@code pos}.
	 *
	 * @param pos the processor
	 * @param title the screen's title
	 */
	void open(BlockPos pos, Component title);
}
