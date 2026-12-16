package com.ravecraft.mod.core.mixer;

/** What the gate and the compressor of a voie do now: written by the audio thread, read by the screen. */
public final class VoieGauge {
	private volatile float reductionDb;
	private volatile boolean open;

	/**
	 * Tells what they did to the last block.
	 *
	 * @param reductionDb how far the compressor turned the voie down, in decibels, 0 or more
	 * @param open whether the gate lets the voie through
	 */
	public void set(float reductionDb, boolean open) {
		this.reductionDb = reductionDb;
		this.open = open;
	}

	/**
	 * How far the compressor turns the voie down.
	 *
	 * @return the reduction, in decibels, 0 or more
	 */
	public float reductionDb() {
		return reductionDb;
	}

	/**
	 * Whether the gate lets the voie through.
	 *
	 * @return true while it does
	 */
	public boolean open() {
		return open;
	}
}
