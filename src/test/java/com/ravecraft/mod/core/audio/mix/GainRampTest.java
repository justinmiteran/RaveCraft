package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class GainRampTest {
	@Test
	void newRampStartsSilent() {
		float[] block = {1, 1, 1, 1};
		new GainRamp().apply(block, block.length, 1);
		assertArrayEquals(new float[] {0, 1 / 3f, 2 / 3f, 1}, block, 1e-6f);
	}

	@Test
	void secondBlockStartsWhereTheFirstEnded() {
		GainRamp ramp = new GainRamp();
		float[] block = new float[4];
		Arrays.fill(block, 1);
		ramp.apply(block, block.length, 0.5);
		Arrays.fill(block, 1);
		ramp.apply(block, block.length, 0.5);
		assertArrayEquals(new float[] {0.5f, 0.5f, 0.5f, 0.5f}, block, 1e-6f);
		assertEquals(0.5, ramp.value(), 1e-9);
	}

	@Test
	void addToAddsTheRampedSignal() {
		float[] from = {1, 1, 1, 1};
		float[] into = {1, 1, 1, 1};
		new GainRamp().addTo(from, into, 4, 1);
		assertArrayEquals(new float[] {1, 4 / 3f, 5 / 3f, 2}, into, 1e-6f);
	}
}
