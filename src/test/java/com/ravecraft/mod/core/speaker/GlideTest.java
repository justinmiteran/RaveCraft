package com.ravecraft.mod.core.speaker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GlideTest {
	private static final double EPS = 1e-9;

	@Test
	void aStepStartsAtTheOldCellAndEndsAtTheNewOne() {
		assertEquals(1, Glide.step(true).shift(0), EPS);
		assertEquals(0.5, Glide.step(true).shift(5), EPS);
		assertEquals(0, Glide.step(true).shift(10), EPS);
		assertEquals(0, Glide.step(true).shift(14), EPS);
		assertEquals(-1, Glide.step(false).shift(0), EPS);
		assertEquals(-1, Glide.step(false).shift(-1), EPS);
	}

	@Test
	void theNextStepStartsWhereTheBlocksAreDrawn() {
		assertEquals(1.2, Glide.step(true).next(true, 8).shift(0), EPS);
		assertEquals(-1.2, Glide.step(false).next(false, 8).shift(0), EPS);
		assertEquals(-0.8, Glide.step(true).next(false, 8).shift(0), EPS, "turned back on the way");
		assertEquals(1, Glide.step(true).next(true, 10).shift(0), EPS, "after a rest");
	}

	@Test
	void aHeldClickNeverRunsAwayFromTheBlocks() {
		Glide glide = Glide.step(true);
		for (int i = 0; i < 50; i++) {
			glide = glide.next(true, 8);
		}
		assertEquals(1.25, glide.shift(0), 1e-6);
	}

	@Test
	void theMastStaysInTheTripod() {
		assertEquals(0, Glide.mastBottom(0), EPS);
		assertEquals(0, Glide.mastBottom(-0.75), EPS);
		assertEquals(0.25, Glide.mastBottom(-1), EPS);
		assertEquals(-0.2, Glide.mastBottom(0.2), EPS, "still above the joint, when two steps follow each other");
	}

	@Test
	void thePlateCoversTheCollarOnceDown() {
		assertTrue(Glide.collarShown(0));
		assertTrue(Glide.collarShown(-0.9));
		assertFalse(Glide.collarShown(-1));
	}

	@Test
	void theChainFillsTheGapUnderTheMotorAndStaysInIt() {
		assertEquals(1, Glide.chainHeight(0), EPS);
		assertEquals(1, Glide.chainHeight(0.5), EPS);
		assertEquals(0.75, Glide.chainHeight(1), EPS);
		assertEquals(1.2, Glide.chainHeight(-0.2), EPS);
		assertEquals(0, Glide.chainHeight(2), EPS);
	}
}
