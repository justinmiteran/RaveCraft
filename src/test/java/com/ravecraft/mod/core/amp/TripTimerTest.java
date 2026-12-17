package com.ravecraft.mod.core.amp;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TripTimerTest {
	@Test
	void tripsAfterSixtyTicksOver() {
		TripTimer t = new TripTimer();
		t.update(1.9, 100);
		assertFalse(t.due(159));
		assertTrue(t.due(160));
	}

	@Test
	void exactlyTheTripRatioNeverTrips() {
		TripTimer t = new TripTimer();
		t.update(1.5, 0);
		assertFalse(t.running());
		assertFalse(t.due(1000));
	}

	@Test
	void droppingBelowResets() {
		TripTimer t = new TripTimer();
		t.update(2, 0);
		t.update(1.2, 30);
		t.update(2, 40);
		assertFalse(t.due(99));
		assertTrue(t.due(100));
	}

	@Test
	void stayingOverKeepsTheStart() {
		TripTimer t = new TripTimer();
		t.update(2, 0);
		t.update(1.8, 30);
		assertTrue(t.due(60));
	}
}
