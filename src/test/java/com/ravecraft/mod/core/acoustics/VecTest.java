package com.ravecraft.mod.core.acoustics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class VecTest {
	@Test
	void measuresTheStraightDistance() {
		assertEquals(5, new Vec(1, 2, 3).distance(new Vec(4, 6, 3)), 1e-12);
		assertEquals(0, new Vec(1, 2, 3).distance(new Vec(1, 2, 3)));
	}

	@Test
	void isCloserThanOnlyStrictly() {
		Vec eye = new Vec(0, 0, 0);
		assertTrue(new Vec(63.9, 0, 0).closerThan(eye, 64));
		assertFalse(new Vec(64, 0, 0).closerThan(eye, 64));
		assertFalse(new Vec(50, 0, 64).closerThan(eye, 64));
	}
}
