package com.ravecraft.mod.core.mixer;

/**
 * What a player sets on the Master section of a table.
 *
 * @param levelDb the Master fader, a {@link DbStep}
 */
public record MasterSettings(int levelDb) {
	/** A fresh Master: at 0 dB. */
	public static final MasterSettings DEFAULT = new MasterSettings(0);

	/** Clamps the level. */
	public MasterSettings {
		levelDb = DbStep.clamp(levelDb);
	}
}
