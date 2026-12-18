package com.ravecraft.mod.core.mixer;

import java.util.ArrayList;
import java.util.List;

/**
 * What only a digital mixer does to a voie. Fresh, it changes nothing: so it stays on an analog one.
 *
 * @param cutHz the low cut's frequency, from {@link #MIN_CUT} to {@link #MAX_CUT}; {@link VoieSettings#lowCut} turns it on
 * @param gate the noise gate
 * @param comp the compressor
 * @param bands the equalizer, always {@link #BANDS} bands; only the first and the last can be shelves
 * @param dcas the {@link Dca} that command the voie, one bit each
 */
public record VoieProcessing(int cutHz, Gate gate, Compressor comp, List<EqBand> bands, int dcas) {
	/** How many bands the equalizer has. */
	public static final int BANDS = 4;
	/** The lowest low cut, in hertz. */
	public static final int MIN_CUT = 20;
	/** The highest low cut, in hertz. */
	public static final int MAX_CUT = 400;
	/** The analog mixer's low cut, in hertz, where a fresh one sits too. */
	public static final int FRESH_CUT = 80;
	/** A voie not treated. */
	public static final VoieProcessing DEFAULT = new VoieProcessing(FRESH_CUT, Gate.DEFAULT, Compressor.DEFAULT,
			List.of(), 0);

	/** Clamps the cut, pads or cuts the bands, and drops unknown DCA. */
	public VoieProcessing {
		cutHz = Math.clamp(cutHz, MIN_CUT, MAX_CUT);
		bands = fitBands(bands);
		dcas &= Dca.ALL;
	}

	/** Pads with fresh bands or cuts to {@link #BANDS}; only the first and the last keep their shelf. */
	static List<EqBand> fitBands(List<EqBand> bands) {
		List<EqBand> out = new ArrayList<>(BANDS);
		for (int i = 0; i < BANDS; i++) {
			EqBand band = i < bands.size() ? bands.get(i) : EqBand.fresh(i);
			out.add(canShelve(i) ? band : band.withShelf(false));
		}
		return List.copyOf(out);
	}

	/**
	 * Whether a band can be a shelf.
	 *
	 * @param band the band, from 0
	 * @return true for the first and the last
	 */
	public static boolean canShelve(int band) {
		return band == 0 || band == BANDS - 1;
	}

	/**
	 * These settings with one band replaced.
	 *
	 * @param index the band, from 0; ignored when out of range
	 * @param value the band
	 * @return the new settings
	 */
	public VoieProcessing withBand(int index, EqBand value) {
		return new VoieProcessing(cutHz, gate, comp, replaceBand(bands, index, value), dcas);
	}

	/** The bands with one replaced; as they are when {@code index} is out of range. */
	static List<EqBand> replaceBand(List<EqBand> bands, int index, EqBand value) {
		if (index < 0 || index >= BANDS) {
			return bands;
		}
		List<EqBand> next = new ArrayList<>(bands);
		next.set(index, value);
		return next;
	}

	/**
	 * These settings with another value of the low cut's frequency.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public VoieProcessing withCutHz(int value) {
		return new VoieProcessing(value, gate, comp, bands, dcas);
	}

	/**
	 * These settings with another value of the gate.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public VoieProcessing withGate(Gate value) {
		return new VoieProcessing(cutHz, value, comp, bands, dcas);
	}

	/**
	 * These settings with another value of the compressor.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public VoieProcessing withComp(Compressor value) {
		return new VoieProcessing(cutHz, gate, value, bands, dcas);
	}

	/**
	 * Whether a DCA commands the voie.
	 *
	 * @param dca the DCA, from 0
	 * @return true when it does; false for an unknown one
	 */
	public boolean inDca(int dca) {
		return (dcas & bit(dca)) != 0;
	}

	/**
	 * These settings with the voie put under a DCA, or taken out of it.
	 *
	 * @param dca the DCA, from 0; ignored when out of range
	 * @param in whether it commands the voie
	 * @return the new settings
	 */
	public VoieProcessing withDca(int dca, boolean in) {
		return new VoieProcessing(cutHz, gate, comp, bands, in ? dcas | bit(dca) : dcas & ~bit(dca));
	}

	private static int bit(int dca) {
		return dca < 0 || dca >= Dca.COUNT ? 0 : 1 << dca;
	}
}
