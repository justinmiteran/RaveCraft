package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EqCurveTest {
	private static VoieSettings band(int index, int gainDb) {
		VoieProcessing fresh = VoieProcessing.DEFAULT;
		return VoieSettings.DEFAULT.withProcessing(fresh.withBand(index, fresh.bands().get(index).withGain(gainDb)));
	}

	@Test
	void aFreshVoieIsFlat() {
		EqCurve curve = new EqCurve(VoieSettings.DEFAULT);
		for (double hz : new double[] {20, 400, 20_000}) {
			assertEquals(0, curve.db(hz), 1e-6);
		}
		assertEquals(0, curve.strongest(20, 20_000), 1e-6);
	}

	@Test
	void theLowCutShowsOnlyWhenOn() {
		assertEquals(0, new EqCurve(VoieSettings.DEFAULT).db(20), 1e-6);
		EqCurve cut = new EqCurve(VoieSettings.DEFAULT.withLowCut(true));
		assertEquals(-6, cut.db(80), 0.1);
		assertTrue(cut.db(20) < -40);
		assertEquals(0, cut.strongest(20, 200), 1e-6, "the strongest point is the equalizer's alone");
	}

	@Test
	void anOutputHasNoLowCut() {
		EqCurve curve = new EqCurve(band(1, -12).processing().bands());
		assertEquals(0, curve.db(20), 0.1);
		assertEquals(-12, curve.db(400), 0.1);
	}

	@Test
	void theStrongestPointKeepsItsSign() {
		EqCurve curve = new EqCurve(band(1, -12));
		assertTrue(curve.strongest(200, 2_000) < -10);
		assertEquals(-12, curve.db(400), 0.1);
	}

	@Test
	void aFrequencyHasItsPlaceAcrossTheCurve() {
		assertEquals(20, EqCurve.hz(0), 1e-6);
		assertEquals(20_000, EqCurve.hz(1), 1e-6);
		assertEquals(0.5, EqCurve.place(EqCurve.hz(0.5)), 1e-9);
		assertEquals(1 / 3.0, EqCurve.place(200), 1e-9);
	}
}
