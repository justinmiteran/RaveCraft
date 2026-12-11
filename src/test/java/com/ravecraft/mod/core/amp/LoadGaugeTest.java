package com.ravecraft.mod.core.amp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LoadGaugeTest {
	@Test
	void fullPowerIsStillGood() {
		assertEquals(LoadGauge.GOOD, LoadGauge.of(PowerLoad.of(400, 400, false)));
	}

	@Test
	void upToOneAndAHalfIsHot() {
		assertEquals(LoadGauge.HOT, LoadGauge.of(PowerLoad.of(600, 400, false)));
	}

	@Test
	void beyondOneAndAHalfIsOver() {
		assertEquals(LoadGauge.OVER, LoadGauge.of(PowerLoad.of(601, 400, false)));
	}

	@Test
	void aTrippedChannelIsProtected() {
		assertEquals(LoadGauge.PROTECTED, LoadGauge.of(PowerLoad.of(800, 400, true)));
	}

	@Test
	void noLoadIsGood() {
		assertEquals(LoadGauge.GOOD, LoadGauge.of(ChannelLoad.NONE));
	}

	@Test
	void aChannelWithNoPowerHidesItsReading() {
		assertFalse(LoadGauge.shown(ChannelLoad.NONE));
	}

	@Test
	void aPoweredChannelShowsItsReading() {
		assertTrue(LoadGauge.shown(PowerLoad.of(100, 400, false)));
	}

	@Test
	void aTrippedChannelShowsProtectionEvenWithNoPower() {
		assertTrue(LoadGauge.shown(new ChannelLoad(0, 0, LoadState.PROTECTED)));
	}
}
