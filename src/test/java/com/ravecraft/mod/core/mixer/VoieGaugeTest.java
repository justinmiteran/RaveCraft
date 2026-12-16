package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class VoieGaugeTest {
	private static void age(VoieGauge gauge, int ticks) {
		for (int i = 0; i < ticks; i++) {
			gauge.age();
		}
	}

	@Test
	void itRestsOnceTheSoundStops() {
		VoieGauge gauge = new VoieGauge();
		gauge.set(8, true);
		age(gauge, 20);
		assertEquals(0, gauge.reductionDb());
		assertFalse(gauge.open());
	}

	@Test
	void itHoldsBetweenTheBlocksOfASound() {
		VoieGauge gauge = new VoieGauge();
		for (int block = 0; block < 5; block++) {
			gauge.set(8, true);
			age(gauge, 5);
			assertEquals(8, gauge.reductionDb());
			assertTrue(gauge.open());
		}
	}
}
