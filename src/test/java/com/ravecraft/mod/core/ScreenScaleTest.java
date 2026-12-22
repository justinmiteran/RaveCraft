package com.ravecraft.mod.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ScreenScaleTest {
	@Test
	void keepsThePlayersScaleWhenTheWindowFits() {
		assertEquals(3, ScreenScale.fit(3, 831, 277));
	}

	@Test
	void stepsDownUntilTheWindowFits() {
		assertEquals(2, ScreenScale.fit(3, 720, 277));
		assertEquals(1, ScreenScale.fit(3, 400, 277));
	}

	@Test
	void countsAPartlyCoveredRowAsTheGameDoes() {
		assertEquals(3, ScreenScale.fit(3, 829, 277));
	}

	@Test
	void neverGoesBelowOne() {
		assertEquals(1, ScreenScale.fit(2, 200, 277));
	}
}
