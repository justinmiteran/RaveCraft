package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MeterScaleTest {
	private static final int SEGMENTS = 20;

	@Test
	void silenceLightsNothing() {
		assertEquals(0, MeterScale.lit(0, SEGMENTS));
		assertEquals(0, MeterScale.lit(0.001, SEGMENTS));
	}

	@Test
	void fullScaleLightsEverySegment() {
		assertEquals(SEGMENTS, MeterScale.lit(1.0, SEGMENTS));
		assertEquals(SEGMENTS, MeterScale.lit(3.0, SEGMENTS));
	}

	@Test
	void halfAmplitudeLightsAlmostAll() {
		// -6 dBFS on a 48 dB scale: 42/48 of 20 segments, rounded up
		assertEquals(18, MeterScale.lit(0.5, SEGMENTS));
	}
}
