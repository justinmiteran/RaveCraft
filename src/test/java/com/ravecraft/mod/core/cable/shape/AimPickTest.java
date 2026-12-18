package com.ravecraft.mod.core.cable.shape;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class AimPickTest {
	private static final Vec EYE = new Vec(0, 0, 0);
	private static final Vec EAST = new Vec(1, 0, 0);
	private static final double REACH = 64;

	@Test
	void picksTheTargetNearestTheLine() {
		List<Vec> targets = List.of(new Vec(10, 1.5, 0), new Vec(10, 0.3, 0), new Vec(20, 0, 3));
		assertEquals(OptionalInt.of(1), AimPick.nearest(EYE, EAST, targets, REACH));
	}

	@Test
	void ignoresTargetsBehindOrTooFar() {
		List<Vec> targets = List.of(new Vec(-5, 0, 0), new Vec(70, 0, 0));
		assertEquals(OptionalInt.empty(), AimPick.nearest(EYE, EAST, targets, REACH));
	}

	@Test
	void ignoresTargetsOutsideTheCone() {
		assertEquals(OptionalInt.empty(), AimPick.nearest(EYE, EAST, List.of(new Vec(10, 2, 0)), REACH));
	}

	@Test
	void aNearTargetGetsAtLeastHalfABlockOfSlack() {
		assertEquals(OptionalInt.of(0), AimPick.nearest(EYE, EAST, List.of(new Vec(2, 0.5, 0)), REACH));
	}

	@Test
	void theLookNeedNotBeOfUnitLength() {
		assertEquals(OptionalInt.of(0), AimPick.nearest(EYE, new Vec(4, 0, 0), List.of(new Vec(10, 0, 0)), REACH));
	}
}
