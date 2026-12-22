package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PeakHoldTest {
	@Test
	void raiseKeepsTheLoudest() {
		PeakHold hold = new PeakHold();
		hold.raise(0.5f);
		hold.raise(0.3f);
		assertEquals(0.5f, hold.peak());
	}

	@Test
	void fallScalesThePeak() {
		PeakHold hold = new PeakHold();
		hold.raise(0.5f);
		hold.fall(0.5f);
		assertEquals(0.25f, hold.peak());
	}

	@Test
	void commitRaisesToTheSumOfTheBlock() {
		PeakHold hold = new PeakHold();
		hold.add(0.2f);
		hold.add(0.3f);
		hold.commit();
		assertEquals(0.5f, hold.peak(), 1e-6);
		hold.commit();
		assertEquals(0.5f, hold.peak(), 1e-6);
	}
}
