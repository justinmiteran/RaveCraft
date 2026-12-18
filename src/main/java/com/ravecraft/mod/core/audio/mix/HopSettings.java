package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.List;

/**
 * What the crossing of a mixer table reads from it.
 *
 * @param voie the voie entered
 * @param aux the Aux left by, ignored for the Master
 * @param master the Master of the table
 * @param effectDb how much the voie sends to each effect of the table, in order
 */
public record HopSettings(VoieSettings voie, AuxSettings aux, MasterSettings master, List<Integer> effectDb) {
	/** The settings of a table just placed. */
	public static final HopSettings DEFAULT = new HopSettings(VoieSettings.DEFAULT, AuxSettings.DEFAULT,
			MasterSettings.DEFAULT);

	/**
	 * What the crossing of an analog table reads: its one effect is the reverb.
	 *
	 * @param voie the voie entered
	 * @param aux the Aux left by, ignored for the Master
	 * @param master the Master of the table
	 */
	public HopSettings(VoieSettings voie, AuxSettings aux, MasterSettings master) {
		this(voie, aux, master, List.of(voie.revDb()));
	}
}
