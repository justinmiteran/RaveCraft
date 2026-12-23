package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.amp.ChannelLoad;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** An amplifier placed as a block, as the cable network drives it. */
public interface PlacedAmplifier {
	/**
	 * Where it stands.
	 *
	 * @return its position
	 */
	BlockPos getBlockPos();

	/**
	 * Trips the protection of a channel: its speakers fall silent until the amplifier is switched off and on.
	 *
	 * @param channel 0 for channel A to 3 for D
	 */
	void trip(int channel);

	/**
	 * What a channel is asked to deliver; a tripped channel is protected even before its load is computed.
	 *
	 * @param channel 0 for channel A to 3 for D
	 * @return its load
	 */
	ChannelLoad load(int channel);

	/**
	 * How many channels it has, as its model says.
	 *
	 * @return the count
	 */
	int channels();

	/**
	 * Remembers what the channels are asked to deliver, and sends it to the clients when it changed. Memory only: the
	 * cables compute it again as they load.
	 *
	 * @param loads the load of each channel, from A, one per channel
	 */
	void loads(List<ChannelLoad> loads);

	/**
	 * {@code state} with the LEDs this amplifier shows.
	 *
	 * @param state its block's state
	 * @param signalA whether input A gets a playing signal
	 * @param signalB whether input B gets a playing signal
	 * @return the state to show
	 */
	BlockState showingLeds(BlockState state, boolean signalA, boolean signalB);
}
