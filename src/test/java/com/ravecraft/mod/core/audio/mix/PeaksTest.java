package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PeaksTest {
	@Test
	void theLoudestSampleCountsWhateverItsSign() {
		assertEquals(0.75f, Peaks.of(new float[] {0.5f, -0.75f, 0.25f}));
	}

	@Test
	void anEmptyBlockIsSilent() {
		assertEquals(0f, Peaks.of(new float[0]));
	}
}
