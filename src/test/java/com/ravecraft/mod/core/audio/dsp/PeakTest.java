package com.ravecraft.mod.core.audio.dsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PeakTest {
	private static final double RATE = 48_000;

	static double gainDb(Peak peak, double hz) {
		double in = 0;
		double out = 0;
		int settle = (int) RATE / 2;
		for (int i = 0; i < settle * 2; i++) {
			double x = Math.sin(2 * Math.PI * hz * i / RATE);
			double y = peak.next(x);
			if (i >= settle) {
				in += x * x;
				out += y * y;
			}
		}
		return 10 * Math.log10(out / in);
	}

	@Test
	void boostsItsBand() {
		Peak at = Peak.of(RATE, 2_500, 0.7);
		at.gainDb(15);
		assertEquals(15, gainDb(at, 2_500), 0.5);
		Peak low = Peak.of(RATE, 2_500, 0.7);
		low.gainDb(15);
		assertTrue(gainDb(low, 100) < 1);
	}
}
