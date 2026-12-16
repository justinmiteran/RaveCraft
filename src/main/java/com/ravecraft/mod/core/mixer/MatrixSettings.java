package com.ravecraft.mod.core.mixer;

import java.util.ArrayList;
import java.util.List;

/**
 * What a player sets on a Matrix output of a mixer: a mix of the other outputs of its table.
 *
 * @param levelDb the output level, a {@link DbStep}
 * @param masterDb how much of the Master it takes, a {@link DbStep}
 * @param auxDb how much of each Aux of the table it takes, always {@link VoieSettings#MAX_SENDS}
 */
public record MatrixSettings(int levelDb, int masterDb, List<Integer> auxDb) {
	/** A fresh Matrix plays the Master, so that a speaker plugged into it sounds. */
	public static final MatrixSettings DEFAULT = new MatrixSettings(0, 0, List.of());

	/** Clamps the levels; the Aux not listed are off. */
	public MatrixSettings {
		levelDb = DbStep.clamp(levelDb);
		masterDb = DbStep.clamp(masterDb);
		auxDb = VoieSettings.fitSends(auxDb);
	}

	/**
	 * These settings at another level.
	 *
	 * @param value the output level
	 * @return the new settings
	 */
	public MatrixSettings withLevel(int value) {
		return new MatrixSettings(value, masterDb, auxDb);
	}

	/**
	 * These settings with another level of the Master.
	 *
	 * @param value the level
	 * @return the new settings
	 */
	public MatrixSettings withMaster(int value) {
		return new MatrixSettings(levelDb, value, auxDb);
	}

	/**
	 * These settings with another level of an Aux.
	 *
	 * @param aux the Aux in the table, from 0; ignored when out of range
	 * @param value the level
	 * @return the new settings
	 */
	public MatrixSettings withAux(int aux, int value) {
		if (aux < 0 || aux >= auxDb.size()) {
			return this;
		}
		List<Integer> next = new ArrayList<>(auxDb);
		next.set(aux, value);
		return withAuxes(next);
	}

	/**
	 * These settings with the levels of every Aux replaced.
	 *
	 * @param value the levels
	 * @return the new settings
	 */
	public MatrixSettings withAuxes(List<Integer> value) {
		return new MatrixSettings(levelDb, masterDb, value);
	}
}
