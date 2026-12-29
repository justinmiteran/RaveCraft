package com.ravecraft.mod.core.mixer;

import com.ravecraft.mod.core.dsp.Limiter;

/** The level that leaves a gate, a compressor or a limiter for each level that enters, to draw them. */
public final class LevelCurve {
	private LevelCurve() {
	}

	/**
	 * What a gate lets out.
	 *
	 * @param gate the gate
	 * @param inDb the level in, in decibels
	 * @return the level out, in decibels
	 */
	public static double gate(Gate gate, double inDb) {
		return gate.on() && inDb < gate.thresholdDb() ? inDb - gate.depthDb() : inDb;
	}

	/**
	 * What a compressor lets out, its make-up gain included.
	 *
	 * @param comp the compressor
	 * @param inDb the level in, in decibels
	 * @return the level out, in decibels
	 */
	public static double comp(Compressor comp, double inDb) {
		return comp.on() ? inDb - comp.reductionDb(inDb) + comp.makeupDb() : inDb;
	}

	/**
	 * What a limiter lets out.
	 *
	 * @param limiter the limiter
	 * @param inDb the level in, in decibels
	 * @return the level out, in decibels
	 */
	public static double limiter(Limiter limiter, double inDb) {
		return limiter.on() ? Math.min(inDb, limiter.thresholdDb()) : inDb;
	}
}
