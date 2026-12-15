package com.ravecraft.mod.core.mixer;

/**
 * What a player sets on an Aux output of a mixer.
 *
 * @param levelDb the output level, a {@link DbStep}
 * @param preFader whether the voies send to it before their fader
 */
public record AuxSettings(int levelDb, boolean preFader) {
	/** A fresh Aux: at 0 dB, before the fader. */
	public static final AuxSettings DEFAULT = new AuxSettings(0, true);

	/** Clamps the level. */
	public AuxSettings {
		levelDb = DbStep.clamp(levelDb);
	}
}
