package com.ravecraft.mod.core.mixer;

/**
 * What a player sets on one effect of a digital mixer. The settings of the kind not in use are kept.
 *
 * @param kind a reverb or a delay
 * @param reverb the reverb's place
 * @param timeMs the time between two echoes of the delay, from {@link #MIN_TIME} to {@link #MAX_TIME} milliseconds
 * @param repeats how much each echo keeps of the last one, from 0 to {@link #MAX_REPEATS} percent
 * @param returnDb how much of the effect the Master plays, a {@link DbStep}
 */
public record EffectSettings(EffectKind kind, ReverbType reverb, int timeMs, int repeats, int returnDb) {
	/** The shortest delay, in milliseconds. */
	public static final int MIN_TIME = 20;
	/** The longest delay, in milliseconds. */
	public static final int MAX_TIME = 2000;
	/** The most an echo keeps of the last one, in percent: under 100, so that it dies out. */
	public static final int MAX_REPEATS = 90;
	/** The time of a fresh delay: three quarters of a beat at 120 BPM. */
	static final int FRESH_TIME = 375;
	private static final int FRESH_REPEATS = 40;

	/** Clamps every field. */
	public EffectSettings {
		timeMs = Math.clamp(timeMs, MIN_TIME, MAX_TIME);
		repeats = Math.clamp(repeats, 0, MAX_REPEATS);
		returnDb = DbStep.clamp(returnDb);
	}

	/**
	 * The effect a fresh block has at a place: a reverb first, then a delay.
	 *
	 * @param slot the place in the block, from 0
	 * @return its settings
	 */
	public static EffectSettings fresh(int slot) {
		return new EffectSettings(slot == 0 ? EffectKind.REVERB : EffectKind.DELAY, ReverbType.ROOM, FRESH_TIME,
				FRESH_REPEATS, 0);
	}

	/**
	 * These settings with another kind.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public EffectSettings withKind(EffectKind value) {
		return new EffectSettings(value, reverb, timeMs, repeats, returnDb);
	}

	/**
	 * These settings with another reverb.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public EffectSettings withReverb(ReverbType value) {
		return new EffectSettings(kind, value, timeMs, repeats, returnDb);
	}

	/**
	 * These settings with another delay time.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public EffectSettings withTime(int value) {
		return new EffectSettings(kind, reverb, value, repeats, returnDb);
	}

	/**
	 * These settings with another share of the last echo.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public EffectSettings withRepeats(int value) {
		return new EffectSettings(kind, reverb, timeMs, value, returnDb);
	}

	/**
	 * These settings with another return into the Master.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public EffectSettings withReturn(int value) {
		return new EffectSettings(kind, reverb, timeMs, repeats, value);
	}
}
