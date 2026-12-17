package com.ravecraft.mod.core.controls;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class WheelTest {
	@Test
	void aNotchIsOneStepUpOrDown() {
		assertEquals(1, Wheel.step(1.0));
		assertEquals(-1, Wheel.step(-3.0));
		assertEquals(0, Wheel.step(0.0));
	}
}
