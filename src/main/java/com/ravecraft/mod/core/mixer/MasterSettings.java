package com.ravecraft.mod.core.mixer;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * What a player sets on the Master section of a table.
 *
 * @param levelDb the Master fader, a {@link DbStep}
 * @param reverb the table's reverb
 * @param returnDb how much of the reverb comes back into the Master, a {@link DbStep}
 * @param processing its treatments, only on a digital mixer
 * @param dcaDb the level of each {@link Dca}, a {@link DbStep}, only on a digital mixer; always {@link Dca#COUNT}
 */
public record MasterSettings(int levelDb, ReverbType reverb, int returnDb, OutputProcessing processing,
		List<Integer> dcaDb) {
	/** A fresh Master: at 0 dB, a room reverb returned at 0 dB, the DCA at 0 dB. */
	public static final MasterSettings DEFAULT = new MasterSettings(0, ReverbType.ROOM, 0, OutputProcessing.DEFAULT,
			List.of());

	/** Clamps the levels, and pads or cuts those of the DCA. */
	public MasterSettings {
		levelDb = DbStep.clamp(levelDb);
		returnDb = DbStep.clamp(returnDb);
		dcaDb = Stream.concat(dcaDb.stream().map(DbStep::clamp), Stream.generate(() -> 0)).limit(Dca.COUNT).toList();
	}

	/**
	 * These settings at another level.
	 *
	 * @param value the Master fader
	 * @return the new settings
	 */
	public MasterSettings withLevel(int value) {
		return new MasterSettings(value, reverb, returnDb, processing, dcaDb);
	}

	/**
	 * These settings with another reverb.
	 *
	 * @param value the reverb
	 * @return the new settings
	 */
	public MasterSettings withReverb(ReverbType value) {
		return new MasterSettings(levelDb, value, returnDb, processing, dcaDb);
	}

	/**
	 * These settings with another reverb return.
	 *
	 * @param value the return level
	 * @return the new settings
	 */
	public MasterSettings withReturn(int value) {
		return new MasterSettings(levelDb, reverb, value, processing, dcaDb);
	}

	/**
	 * These settings with other treatments.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public MasterSettings withProcessing(OutputProcessing value) {
		return new MasterSettings(levelDb, reverb, returnDb, value, dcaDb);
	}

	/**
	 * These settings with another level of a DCA.
	 *
	 * @param dca the DCA, from 0; ignored when out of range
	 * @param db the new level
	 * @return the new settings
	 */
	public MasterSettings withDca(int dca, int db) {
		if (dca < 0 || dca >= Dca.COUNT) {
			return this;
		}
		List<Integer> next = new ArrayList<>(dcaDb);
		next.set(dca, db);
		return new MasterSettings(levelDb, reverb, returnDb, processing, next);
	}
}
