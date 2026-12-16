package com.ravecraft.mod.core.mixer;

import java.util.List;

/**
 * What a player sets on an Aux output of a mixer.
 *
 * @param levelDb the output level, a {@link DbStep}
 * @param preFader whether the voies send to it before their fader
 * @param processing its treatments, only on a digital mixer
 * @param effectDb how much of each effect of the table it plays, always {@link VoieSettings#MAX_EFFECTS}
 */
public record AuxSettings(int levelDb, boolean preFader, OutputProcessing processing, List<Integer> effectDb) {
	/** A fresh Aux: at 0 dB, before the fader, without effects. */
	public static final AuxSettings DEFAULT = new AuxSettings(0, true, OutputProcessing.DEFAULT, List.of());

	/** Clamps the levels; the effects not listed are off. */
	public AuxSettings {
		levelDb = DbStep.clamp(levelDb);
		effectDb = VoieSettings.fitLevels(effectDb, VoieSettings.MAX_EFFECTS);
	}

	/**
	 * These settings with another level.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public AuxSettings withLevel(int value) {
		return new AuxSettings(value, preFader, processing, effectDb);
	}

	/**
	 * These settings with another value of the pre-fader switch.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public AuxSettings withPreFader(boolean value) {
		return new AuxSettings(levelDb, value, processing, effectDb);
	}

	/**
	 * These settings with other treatments.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public AuxSettings withProcessing(OutputProcessing value) {
		return new AuxSettings(levelDb, preFader, value, effectDb);
	}

	/**
	 * These settings with another level of one effect.
	 *
	 * @param effect the effect in the table, from 0; ignored when out of range
	 * @param value the level
	 * @return the new settings
	 */
	public AuxSettings withEffect(int effect, int value) {
		return withEffects(VoieSettings.withLevel(effectDb, effect, value));
	}

	/**
	 * These settings with the levels of every effect replaced.
	 *
	 * @param value the levels
	 * @return the new settings
	 */
	public AuxSettings withEffects(List<Integer> value) {
		return new AuxSettings(levelDb, preFader, processing, value);
	}
}
