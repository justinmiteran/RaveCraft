package com.ravecraft.mod.core.mixer;

/**
 * What a player sets on an Aux output of a mixer.
 *
 * @param levelDb the output level, a {@link DbStep}
 * @param preFader whether the voies send to it before their fader
 * @param processing its treatments, only on a digital mixer
 */
public record AuxSettings(int levelDb, boolean preFader, OutputProcessing processing) {
	/** A fresh Aux: at 0 dB, before the fader. */
	public static final AuxSettings DEFAULT = new AuxSettings(0, true, OutputProcessing.DEFAULT);

	/** Clamps the level. */
	public AuxSettings {
		levelDb = DbStep.clamp(levelDb);
	}

	/**
	 * These settings with another level.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public AuxSettings withLevel(int value) {
		return new AuxSettings(value, preFader, processing);
	}

	/**
	 * These settings with another value of the pre-fader switch.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public AuxSettings withPreFader(boolean value) {
		return new AuxSettings(levelDb, value, processing);
	}

	/**
	 * These settings with other treatments.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public AuxSettings withProcessing(OutputProcessing value) {
		return new AuxSettings(levelDb, preFader, value);
	}
}
