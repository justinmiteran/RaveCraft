package com.ravecraft.mod.core.cable.shape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.Vec;
import org.junit.jupiter.api.Test;

class LooseTailTest {
	private static final double EPS = 1e-9;

	/** A floor whose top is at y = 10, everywhere. */
	private static final CableCurve.Ground FLOOR = (x, y, z) -> y < 10 ? 10 : Double.NaN;

	@Test
	void hangsStraightDownWhenTheGroundIsFar() {
		Vec clip = new Vec(0.5, 12, 0);
		LooseTail tail = LooseTail.of(new Vec(3, 13, 0), clip, FLOOR);
		Vec end = tail.points().getLast();
		assertEquals(new Vec(0.5, 12 - LooseTail.LENGTH, 0), end);
		assertEquals(end, tail.plug());
		assertEquals(new Vec(0, -1, 0), tail.out());
	}

	@Test
	void trailsOnTheGroundAwayFromTheCableWhenClippedToTheFloor() {
		Vec clip = new Vec(0.5, 10, 0.5);
		LooseTail tail = LooseTail.of(new Vec(-2, 10.2, 0.4), clip, FLOOR);
		Vec end = tail.points().getLast();
		assertEquals(1, tail.points().size(), "no drop on the floor");
		assertEquals(10 + CableCurve.REST, end.y(), EPS);
		assertEquals(0.5 + LooseTail.LENGTH, end.x(), EPS);
		assertEquals(0.5, end.z(), EPS);
		assertEquals(new Vec(1, 0, 0), tail.out());
		assertTrue(tail.plug().y() > 10, "the plug lies on the floor, not in it");
	}

	@Test
	void fallsToTheGroundThenTrailsWhenTheClipIsLow() {
		Vec clip = new Vec(0.5, 10.25, 0);
		LooseTail tail = LooseTail.of(new Vec(0.5, 10.5, 3), clip, FLOOR);
		Vec drop = tail.points().getFirst();
		Vec end = tail.points().getLast();
		assertEquals(2, tail.points().size());
		assertEquals(new Vec(0.5, 10 + CableCurve.REST, 0), drop);
		assertTrue(end.z() < -0.2, "trails on, away from the cable: " + end);
		assertEquals(new Vec(0, 0, -1), tail.out());
	}

	@Test
	void trailsSomeWayWhenTheCableComesStraightDown() {
		LooseTail tail = LooseTail.of(new Vec(0.5, 11, 0.5), new Vec(0.5, 10, 0.5), FLOOR);
		assertEquals(0, tail.out().y(), EPS);
		assertEquals(1, Math.abs(tail.out().x()) + Math.abs(tail.out().z()), EPS);
	}
}
