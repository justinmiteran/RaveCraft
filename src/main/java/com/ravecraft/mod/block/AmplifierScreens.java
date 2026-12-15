package com.ravecraft.mod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Opens an amplifier's screen on the client. */
@FunctionalInterface
public interface AmplifierScreens {
	/**
	 * Opens the screen of the amplifier at {@code pos}.
	 *
	 * @param pos the amplifier
	 * @param title the screen's title
	 */
	void open(BlockPos pos, Component title);
}
