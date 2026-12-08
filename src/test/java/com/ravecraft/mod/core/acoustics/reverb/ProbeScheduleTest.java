package com.ravecraft.mod.core.acoustics.reverb;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ProbeScheduleTest {
	@Test
	void neverStartedIsDue() {
		assertTrue(ProbeSchedule.listenerDue(false, 10, 10, 0, 0, 0));
	}

	@Test
	void periodElapsedIsDue() {
		assertTrue(ProbeSchedule.listenerDue(true, 50, 10, 0, 0, 0));
		assertFalse(ProbeSchedule.listenerDue(true, 49, 10, 0, 0, 0));
	}

	@Test
	void movedOneBlockIsDue() {
		assertTrue(ProbeSchedule.listenerDue(true, 11, 10, 0.6, 0, 0.8));
	}

	@Test
	void stillAndRecentIsNotDue() {
		assertFalse(ProbeSchedule.listenerDue(true, 11, 10, 0.5, 0.5, 0.5));
	}

	@Test
	void enteredSlotIsDue() {
		assertTrue(ProbeSchedule.slotDue(true, true, 11, 10));
	}

	@Test
	void runningSlotIsNotDueOnPeriod() {
		assertFalse(ProbeSchedule.slotDue(false, true, 500, 10));
	}

	@Test
	void idleSlotIsDueAfterPeriod() {
		assertTrue(ProbeSchedule.slotDue(false, false, 110, 10));
		assertFalse(ProbeSchedule.slotDue(false, false, 109, 10));
	}
}
