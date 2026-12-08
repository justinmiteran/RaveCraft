package com.ravecraft.mod.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RowScrollTest {
	private static final int ROW_H = 12;
	private final RowScroll scroll = new RowScroll(ROW_H);

	@Test
	void maxIsZeroWhenRowsFit() {
		assertEquals(0, scroll.max(3, 40));
		assertEquals(80, scroll.max(10, 40));
	}

	@Test
	void wheelScrollsOneRowPerNotch() {
		assertTrue(scroll.wheel(-1, 80));
		assertEquals(ROW_H, scroll.offset());
		assertTrue(scroll.wheel(1, 80));
		assertEquals(0, scroll.offset());
	}

	@Test
	void wheelIsClamped() {
		scroll.wheel(-100, 80);
		assertEquals(80, scroll.offset());
		scroll.wheel(100, 80);
		assertEquals(0, scroll.offset());
	}

	@Test
	void wheelWithNothingToScrollIsRefused() {
		assertFalse(scroll.wheel(-1, 0));
		assertEquals(0, scroll.offset());
	}

	@Test
	void clampKeepsOffsetInRange() {
		scroll.set(50);
		scroll.clamp(20);
		assertEquals(20, scroll.offset());
	}

	@Test
	void byMovesWithinRange() {
		scroll.by(ROW_H, 80);
		assertEquals(ROW_H, scroll.offset());
		scroll.by(-2 * ROW_H, 80);
		assertEquals(0, scroll.offset());
	}

	@Test
	void resetGoesBackToTop() {
		scroll.set(30);
		scroll.reset();
		assertEquals(0, scroll.offset());
	}

	@Test
	void rowAtCountsScroll() {
		scroll.set(ROW_H);
		assertEquals(1, scroll.rowAt(5, 10));
		assertEquals(2, scroll.rowAt(ROW_H, 10));
	}

	@Test
	void rowAtPastLastRowIsNone() {
		assertEquals(-1, scroll.rowAt(3 * ROW_H, 3));
		assertEquals(-1, scroll.rowAt(-1 * ROW_H - 1, 3));
	}

	@Test
	void autoStepNearTopGoesUp() {
		assertEquals(-ROW_H, scroll.autoStep(105, 100, 60));
	}

	@Test
	void autoStepNearBottomGoesDown() {
		assertEquals(ROW_H, scroll.autoStep(150, 100, 60));
	}

	@Test
	void autoStepInMiddleIsZero() {
		assertEquals(0, scroll.autoStep(130, 100, 60));
	}
}
