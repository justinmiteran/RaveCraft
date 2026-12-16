package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

class VoieProcessingTest {
	private static final int LOW = -100_000;
	private static final int HIGH = 100_000;

	private static VoieProcessing all(int value) {
		return new VoieProcessing(value, new Gate(true, value, value),
				new Compressor(true, value, value, value, value, value),
				Collections.nCopies(VoieProcessing.BANDS, new EqBand(value, value, value, true)), 0);
	}

	@Test
	void clampsEveryField() {
		VoieProcessing low = all(LOW);
		assertEquals(20, low.cutHz());
		assertEquals(new Gate(true, -60, 0), low.gate());
		assertEquals(new Compressor(true, -60, 10, 1, 20, 0), low.comp());
		assertEquals(new EqBand(20, -15, 30, true), low.bands().getFirst());
		VoieProcessing high = all(HIGH);
		assertEquals(400, high.cutHz());
		assertEquals(new Gate(true, 0, 60), high.gate());
		assertEquals(new Compressor(true, 0, 200, 100, 1000, 20), high.comp());
		assertEquals(new EqBand(20_000, 15, 1000, true), high.bands().getFirst());
	}

	@Test
	void alwaysFourBands() {
		VoieProcessing none = new VoieProcessing(80, Gate.DEFAULT, Compressor.DEFAULT, List.of(), 0);
		assertEquals(VoieProcessing.DEFAULT, none);
		assertEquals(List.of(100, 400, 2000, 8000), none.bands().stream().map(EqBand::hz).toList());
		VoieProcessing six = new VoieProcessing(80, Gate.DEFAULT, Compressor.DEFAULT,
				Collections.nCopies(6, EqBand.fresh(0)), 0);
		assertEquals(List.of(true, false, false, true), six.bands().stream().map(EqBand::shelf).toList());
	}

	@Test
	void aFreshVoieIsNotTreated() {
		assertFalse(VoieProcessing.DEFAULT.gate().on());
		assertFalse(VoieProcessing.DEFAULT.comp().on());
		assertTrue(VoieProcessing.DEFAULT.bands().stream().allMatch(band -> band.gainDb() == 0));
	}

	@Test
	void withMethodsReplaceOneField() {
		EqBand band = EqBand.fresh(1).withHz(500).withGain(3).withQ(200);
		VoieProcessing set = VoieProcessing.DEFAULT.withCutHz(120).withGate(Gate.DEFAULT.withOn(true))
				.withComp(Compressor.DEFAULT.withOn(true)).withBand(1, band).withBand(9, band);
		assertEquals(new VoieProcessing(120, new Gate(true, -40, 40), new Compressor(true, -20, 40, 10, 150, 0),
				List.of(EqBand.fresh(0), new EqBand(500, 3, 200, false), EqBand.fresh(2), EqBand.fresh(3)), 0), set);
	}

	@Test
	void compressorReducesAboveItsThreshold() {
		Compressor comp = Compressor.DEFAULT.withOn(true);
		assertEquals(15, comp.reductionDb(0), 1e-9);
		assertEquals(9, comp.reductionDb(-8), 1e-9);
		assertEquals(0, comp.reductionDb(-30), 1e-9);
		assertEquals(0, comp.withRatio(10).reductionDb(0), 1e-9);
		assertEquals(0, comp.withOn(false).reductionDb(0), 1e-9);
	}
}
