package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.acoustics.Decibels;
import com.ravecraft.mod.core.mixer.Compressor;
import com.ravecraft.mod.core.mixer.Gate;
import com.ravecraft.mod.core.mixer.VoieProcessing;

/**
 * The gate, then the compressor, of a voie: from how loud the voie is, sample by sample, the gain to give it. Each glides
 * at its own speed, also when it is switched on or off, so nothing clicks. Keeps its state between calls. Not
 * thread-safe: one per voie.
 */
public final class Dynamics {
	/** The level silence reads as, in decibels. */
	private static final double FLOOR_DB = -120;
	private static final double FLOOR = Decibels.toAmplitude(FLOOR_DB);
	private static final double FALL_S = 0.020;
	private static final double OPEN_S = 0.001;
	private static final double CLOSE_S = 0.100;
	/** How far under its threshold an open gate closes, so that a level around it does not make it chatter. */
	private static final double HYSTERESIS_DB = 3;
	/** A gain this close to 0 dB is not heard, in decibels. */
	private static final double UNHEARD_DB = 0.01;
	private static final double MS = 1000;

	private final double sampleRate;
	private final double fall;
	private final double fallDb;
	private final double opening;
	private final double closing;
	/** How loud the voie is: rises at once, falls slowly; as an amplitude, then in decibels. */
	private double level = FLOOR;
	private double levelDb = FLOOR_DB;
	private boolean open;
	private double gateDb;
	private double reducedDb;
	private double makeupDb;
	private double reductionDb;

	/**
	 * A gate and a compressor at rest.
	 *
	 * @param sampleRate the sample rate, in hertz
	 */
	public Dynamics(double sampleRate) {
		this.sampleRate = sampleRate;
		this.fall = Math.exp(-1 / (FALL_S * sampleRate));
		this.fallDb = Decibels.fromAmplitude(fall);
		this.opening = part(OPEN_S);
		this.closing = part(CLOSE_S);
	}

	/** The part of the way covered in one sample, for a time constant in seconds. */
	private double part(double seconds) {
		return 1 - Math.exp(-1 / (seconds * sampleRate));
	}

	/**
	 * Whether it leaves the voie alone, so that a block can skip it.
	 *
	 * @param with the settings
	 * @return true when both are off and their gain is back at 0 dB
	 */
	public boolean idle(VoieProcessing with) {
		boolean off = !with.gate().on() && !with.comp().on();
		return off && -gateDb < UNHEARD_DB && reducedDb < UNHEARD_DB && makeupDb == 0;
	}

	/**
	 * Computes the gains of a block.
	 *
	 * @param peaks how loud the voie is at each sample, 0 or more
	 * @param count how many samples
	 * @param with the settings
	 * @param unit the volume that a peak of 1 stands for
	 * @param out where the gains go
	 */
	public void gains(float[] peaks, int count, VoieProcessing with, double unit, float[] out) {
		Gate gate = with.gate();
		Compressor comp = with.comp();
		double attack = part(comp.attackMs() / MS);
		double release = part(comp.releaseMs() / MS);
		double makeupTo = comp.on() ? comp.makeupDb() : 0;
		double makeupStep = (makeupTo - makeupDb) / Math.max(1, count);
		reductionDb = 0;
		for (int i = 0; i < count; i++) {
			follow(peaks[i] * unit);
			gate(gate);
			double wanted = comp.reductionDb(levelDb + gateDb);
			reducedDb += (wanted - reducedDb) * (wanted > reducedDb ? attack : release);
			reductionDb = Math.max(reductionDb, reducedDb);
			out[i] = (float) Decibels.toAmplitude(gateDb - reducedDb + makeupDb + makeupStep * (i + 1));
		}
		makeupDb = makeupTo;
	}

	/**
	 * Applies the gains of a block in place.
	 *
	 * @param gains the gains
	 * @param samples the samples
	 * @param count how many
	 */
	public static void apply(float[] gains, float[] samples, int count) {
		for (int i = 0; i < count; i++) {
			samples[i] *= gains[i];
		}
	}

	private void follow(double peak) {
		if (peak > level) {
			level = peak;
			levelDb = Decibels.fromAmplitude(peak);
		} else if (level > FLOOR) {
			level *= fall;
			levelDb += fallDb;
		}
	}

	private void gate(Gate gate) {
		open = levelDb >= gate.thresholdDb() - (open ? HYSTERESIS_DB : 0);
		double wanted = gate.on() && !open ? -gate.depthDb() : 0;
		gateDb += (wanted - gateDb) * (wanted > gateDb ? opening : closing);
	}

	/**
	 * The compressor's largest reduction in the last block.
	 *
	 * @return the reduction, in decibels, 0 or more
	 */
	public double reductionDb() {
		return reductionDb;
	}

	/**
	 * Whether the gate let the voie through at the end of the last block.
	 *
	 * @return true when the level passes its threshold
	 */
	public boolean open() {
		return open;
	}
}
