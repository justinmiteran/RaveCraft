package com.ravecraft.mod.core.mixer;

/** What the gate and the compressor of a voie, or the limiter of an output, do now: written by the audio thread, read by the screen. */
public final class VoieGauge {
	/** For how many client ticks a reading holds: a block lasts two, and they come in bursts. */
	private static final int HOLD = 10;

	private volatile float reductionDb;
	private volatile boolean open;
	private volatile boolean fresh;
	private int age;

	/**
	 * Tells what they did to the last block.
	 *
	 * @param reductionDb how far the compressor turned the voie down, in decibels, 0 or more
	 * @param open whether the gate lets the voie through
	 */
	public void set(float reductionDb, boolean open) {
		this.reductionDb = reductionDb;
		this.open = open;
		fresh = true;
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

	/** Lets a reading go once nothing has renewed it for a while: the sound stopped. Called once per client tick. */
	public void age() {
		age = fresh ? 0 : age + 1;
		fresh = false;
		if (age == HOLD) {
			reductionDb = 0;
			open = false;
		}
	}
}
