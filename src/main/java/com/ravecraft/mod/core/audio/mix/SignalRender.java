package com.ravecraft.mod.core.audio.mix;

/** A signal that a crossing or a speaker can read, block by block: a stream, or a bus. */
sealed interface SignalRender permits StreamRender, BusRender {
	/**
	 * Writes a block of the signal, rendering it first if it was not yet.
	 *
	 * @param block the number of the block
	 * @param input the streams and settings of this block
	 * @param out where the samples go, filled whole
	 */
	void read(long block, TableMix.Input input, float[] out);
}
