package com.ravecraft.mod.core.cable;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.List;
import org.junit.jupiter.api.Test;

class CableSightTest {
	/** A cable running 100 blocks east from the origin. */
	private static final List<Vec> CABLE = List.of(new Vec(0, 0, 0), new Vec(50, 0, 0), new Vec(100, 0, 0));

	@Test
	void isSeenFromNearAnyOfItsPointsNotOnlyItsFirst() {
		assertTrue(CableSight.anyNear(CABLE, 140, 0, 0, 64));
		assertTrue(CableSight.anyNear(CABLE, 50, 60, 0, 64));
	}

	@Test
	void isNotSeenFromFarFromAllItsPoints() {
		assertFalse(CableSight.anyNear(CABLE, 170, 0, 0, 64));
		assertFalse(CableSight.anyNear(CABLE, 50, 0, 64, 64));
		assertFalse(CableSight.anyNear(List.of(), 0, 0, 0, 64));
	}
}
