package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.mixer.MatrixSettings;

/**
 * An output of the table that a Matrix takes, as it plays. It fades in over its first block, and out over one block once
 * it leaves.
 */
final class SourceRender {
	private final int aux;
	private final BusRender from;
	private final GainRamp ramp = new GainRamp();
	private final float[] samples;
	private boolean leaving;

	/**
	 * A source that starts silent.
	 *
	 * @param aux the Aux of the table it is, -1 for the Master
	 * @param from the output
	 * @param blockSamples the samples of a block
	 */
	SourceRender(int aux, BusRender from, int blockSamples) {
		this.aux = aux;
		this.from = from;
		this.samples = new float[blockSamples];
	}

	/** Whether it plays this output, and was not told to leave. */
	boolean plays(int output, BusRender bus) {
		return !leaving && aux == output && from == bus;
	}

	/** Its next block is its last. */
	void leave() {
		leaving = true;
	}

	/**
	 * Adds a block to the Matrix.
	 *
	 * @param block the number of the block
	 * @param input the streams and settings of this block
	 * @param matrix what the Matrix takes
	 * @param bus where its signal is added
	 * @return whether it plays on after this block
	 */
	boolean render(long block, TableMix.Input input, MatrixSettings matrix, float[] bus) {
		from.read(block, input, samples);
		ramp.addTo(samples, bus, samples.length, leaving ? 0 : HopGain.source(matrix, aux));
		return !leaving;
	}
}
