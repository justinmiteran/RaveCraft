package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.signal.SplitterLeds;
import net.minecraft.world.level.block.state.BlockState;

/** A line splitter placed as a block, as the cable network lights it. */
public interface PlacedSplitter {
	/**
	 * {@code state} with the LEDs this splitter shows.
	 *
	 * @param state its block's state
	 * @param leds what its input and outputs carry
	 * @return the state to show
	 */
	BlockState showingLeds(BlockState state, SplitterLeds leds);
}
