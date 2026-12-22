package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.VoieSettings;

/**
 * What the crossing of a mixer table reads from it.
 *
 * @param voie the voie entered
 * @param aux the Aux left by, ignored for the Master
 * @param master the Master of the table
 */
public record HopSettings(VoieSettings voie, AuxSettings aux, MasterSettings master) {
	/** The settings of a table just placed. */
	public static final HopSettings DEFAULT = new HopSettings(VoieSettings.DEFAULT, AuxSettings.DEFAULT,
			MasterSettings.DEFAULT);
}
