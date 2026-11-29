package com.ravecraft.mod.core.acoustics.radiation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class DriverTest {
	@Test
	void wooferFacesFrontAndPlaysUnderItsCrossover() {
		assertEquals(new Driver(0, 0, 0, -0.25, 0, 0.13, 0, 1800), Driver.woofer(-0.25, 0.13, 1800));
	}

	@Test
	void tweeterFacesFrontAndPlaysOverItsCrossover() {
		assertEquals(new Driver(0, 0, 0, 0.25, 0, 0.025, 1800, 0), Driver.tweeter(0.25, 0.025, 1800));
	}
}
