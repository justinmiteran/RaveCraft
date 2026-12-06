package com.ravecraft.mod.core.acoustics.radiation;

import com.ravecraft.mod.core.acoustics.occlusion.OcclusionGate;

/** The gain an output is heard at, muffled, which ranks it for a source. */
public final class OutputGain {
	private OutputGain() {
	}

	/**
	 * The gain of an output whose bands reach the ear at {@code bands}: the loudest band's when its filter brings the
	 * others down, the mids' alone without one; 0 when it is not powered or not traced yet; then muffled by
	 * {@code lossDb}.
	 *
	 * @param bands the gain of each band at the ear
	 * @param filter whether the output's filter shapes the bands
	 * @param powered whether the output's speaker is powered
	 * @param known whether its occlusion is known
	 * @param lossDb its occlusion and the head's, in decibels
	 * @return the gain heard
	 */
	public static double heard(BandGains bands, boolean filter, boolean powered, boolean known, double lossDb) {
		double gain = filter ? bands.loudest() : bands.mid();
		return OcclusionGate.gain(powered ? gain : 0, known, lossDb);
	}
}
