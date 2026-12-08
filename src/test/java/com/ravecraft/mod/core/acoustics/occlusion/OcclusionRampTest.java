package com.ravecraft.mod.core.acoustics.occlusion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class OcclusionRampTest {
	private static final double RAMP_MS = 200;
	private static final double EPS = 1e-9;

	@Test
	void unknownResetsToZero() {
		OcclusionRamp ramp = new OcclusionRamp(RAMP_MS);
		ramp.step(true, 20, 10, 0);
		assertFalse(ramp.step(false, 20, 10, 50));
		assertEquals(0, ramp.lossDb(), EPS);
		assertEquals(0, ramp.highLossDb(), EPS);
	}

	@Test
	void firstKnownValueIsTakenAtOnce() {
		OcclusionRamp ramp = new OcclusionRamp(RAMP_MS);
		assertTrue(ramp.step(true, 20, 10, 50));
		assertEquals(20, ramp.lossDb(), EPS);
		assertEquals(10, ramp.highLossDb(), EPS);
	}

	@Test
	void laterValuesRamp() {
		OcclusionRamp ramp = new OcclusionRamp(RAMP_MS);
		ramp.step(true, 0, 0, 0);
		ramp.step(true, 20, 10, 50);
		assertEquals(5, ramp.lossDb(), EPS);
		assertEquals(2.5, ramp.highLossDb(), EPS);
	}

	@Test
	void unknownAgainRestartsFromNextValue() {
		OcclusionRamp ramp = new OcclusionRamp(RAMP_MS);
		ramp.step(true, 0, 0, 0);
		ramp.step(false, 0, 0, 50);
		ramp.step(true, 20, 10, 50);
		assertEquals(20, ramp.lossDb(), EPS);
		assertEquals(10, ramp.highLossDb(), EPS);
	}
}
