package com.ravecraft.mod.core.mixer;

import java.util.List;

/** The DCA of a digital table: four faders that each command several voies, on top of their own. */
public final class Dca {
	/** How many a table has. */
	public static final int COUNT = 4;
	/** Every DCA, one bit each. */
	public static final int ALL = (1 << COUNT) - 1;

	private Dca() {
	}

	/**
	 * How much the DCA of a voie change it: their levels add up in decibels.
	 *
	 * @param groups the DCA that command it, one bit each
	 * @param levels the level of each DCA, a {@link DbStep}
	 * @return the amplitude, 0 when one of them is off
	 */
	public static double amplitude(int groups, List<Integer> levels) {
		double gain = 1;
		for (int dca = 0; dca < levels.size(); dca++) {
			if ((groups >> dca & 1) != 0) {
				gain *= DbStep.amplitude(levels.get(dca));
			}
		}
		return gain;
	}
}
