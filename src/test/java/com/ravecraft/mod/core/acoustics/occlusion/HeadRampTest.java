package com.ravecraft.mod.core.acoustics.occlusion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HeadRampTest {
	private static final double RAMP_MS = 200;
	private static final double EPS = 1e-9;

	@Test
	void startsAtFirstPerception() {
		HeadRamp ramp = new HeadRamp(RAMP_MS);
		ramp.step(new ListenerPerception(30, 12, 0.5), 50);
		assertEquals(30, ramp.lossDb(), EPS);
		assertEquals(12, ramp.highLossDb(), EPS);
		assertEquals(0.5, ramp.blur(), EPS);
	}

	@Test
	void movesTowardNewPerception() {
		HeadRamp ramp = new HeadRamp(RAMP_MS);
		ramp.step(ListenerPerception.NONE, 0);
		ramp.step(new ListenerPerception(20, 8, 0.4), 100);
		assertEquals(10, ramp.lossDb(), EPS);
		assertEquals(4, ramp.highLossDb(), EPS);
		assertEquals(0.2, ramp.blur(), EPS);
	}
}
