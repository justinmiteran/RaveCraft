package com.ravecraft.mod.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A bar 100 wide at x 10, for 20 columns of which 5 show: a thumb 25 wide, with 75 pixels for 15 steps. */
class ColumnBarTest {
	private final ColumnBar bar = new ColumnBar();

	private static ColumnBar.View view(int first) {
		return new ColumnBar.View(10, 100, 20, 5, first);
	}

	@Test
	void theThumbRunsFromOneEndToTheOther() {
		assertEquals(25, view(0).thumbW());
		assertEquals(10, view(0).thumbX());
		assertEquals(85, view(15).thumbX());
	}

	@Test
	void draggingTheThumbMovesAColumnEveryFivePixels() {
		assertEquals(0, bar.press(20, view(0)), "grabbing the thumb moves nothing");
		assertEquals(1, bar.drag(25, view(0)));
		assertEquals(6, bar.drag(50, view(1)));
		assertEquals(15, bar.drag(500, view(6)), "no further than the last column");
		assertEquals(0, bar.drag(-500, view(15)));
	}

	@Test
	void pressingBesideTheThumbBringsItUnderTheMouse() {
		assertEquals(15, bar.press(109, view(0)));
		assertTrue(bar.dragging());
		bar.release();
		assertFalse(bar.dragging());
	}

	@Test
	void grabbingTheThumbNeverMovesAColumn() {
		for (int first = 0; first <= 9; first++) {
			ColumnBar.View view = new ColumnBar.View(0, 173, 16, 7, first);
			assertEquals(first, bar.press(view.thumbX() + 1, view));
		}
	}

	@Test
	void nothingToScrollStaysAtTheFirstColumn() {
		ColumnBar.View all = new ColumnBar.View(10, 100, 5, 5, 0);
		assertFalse(all.scrolls());
		assertEquals(0, bar.drag(60, all));
	}
}
