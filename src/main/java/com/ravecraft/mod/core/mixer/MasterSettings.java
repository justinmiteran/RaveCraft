package com.ravecraft.mod.core.mixer;

/**
 * What a player sets on the Master section of a table.
 *
 * @param levelDb the Master fader, a {@link DbStep}
 * @param reverb the table's reverb
 * @param returnDb how much of the reverb comes back into the Master, a {@link DbStep}
 * @param processing its treatments, only on a digital mixer
 */
public record MasterSettings(int levelDb, ReverbType reverb, int returnDb, OutputProcessing processing) {
	/** A fresh Master: at 0 dB, a room reverb returned at 0 dB. */
	public static final MasterSettings DEFAULT = new MasterSettings(0, ReverbType.ROOM, 0, OutputProcessing.DEFAULT);

	/** Clamps the levels. */
	public MasterSettings {
		levelDb = DbStep.clamp(levelDb);
		returnDb = DbStep.clamp(returnDb);
	}

	/**
	 * These settings at another level.
	 *
	 * @param value the Master fader
	 * @return the new settings
	 */
	public MasterSettings withLevel(int value) {
		return new MasterSettings(value, reverb, returnDb, processing);
	}

	/**
	 * These settings with another reverb.
	 *
	 * @param value the reverb
	 * @return the new settings
	 */
	public MasterSettings withReverb(ReverbType value) {
		return new MasterSettings(levelDb, value, returnDb, processing);
	}

	/**
	 * These settings with another reverb return.
	 *
	 * @param value the return level
	 * @return the new settings
	 */
	public MasterSettings withReturn(int value) {
		return new MasterSettings(levelDb, reverb, value, processing);
	}

	/**
	 * These settings with other treatments.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public MasterSettings withProcessing(OutputProcessing value) {
		return new MasterSettings(levelDb, reverb, returnDb, value);
	}
}
