package com.ravecraft.mod.core.acoustics.occlusion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.acoustics.radiation.BandGains;
import org.junit.jupiter.api.Test;

class OutputGainTest {
	private static final BandGains BANDS = new BandGains(0.8, 0.5, 0.2);
	private static final double EPS = 1e-9;

	@Test
	void unpoweredIsSilent() {
		assertEquals(0, OutputGain.heard(BANDS, true, false, true, 0), EPS);
	}

	@Test
	void filterUsesLoudestBand() {
		assertEquals(0.8, OutputGain.heard(BANDS, true, true, true, 0), EPS);
	}

	@Test
	void noFilterUsesMids() {
		assertEquals(0.5, OutputGain.heard(BANDS, false, true, true, 0), EPS);
	}

	@Test
	void unknownOcclusionRanksZero() {
		assertEquals(0, OutputGain.heard(BANDS, true, true, false, 0), EPS);
	}

	@Test
	void lossIsAppliedInDecibels() {
		assertEquals(0.08, OutputGain.heard(BANDS, true, true, true, 20), EPS);
	}
}
