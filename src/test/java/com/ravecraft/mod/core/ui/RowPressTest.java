package com.ravecraft.mod.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RowPressTest {
	private final RowPress press = new RowPress();

	@Test
	void pressWithoutMoveIsClick() {
		press.press(2, 10, false);
		assertEquals(new RowPress.Click(2, false), press.release());
	}

	@Test
	void doubleClickIsKept() {
		press.press(2, 10, true);
		assertEquals(new RowPress.Click(2, true), press.release());
	}

	@Test
	void moveBeyondThresholdDrags() {
		press.press(2, 10, false);
		press.move(10 + RowDrag.THRESHOLD + 1);
		assertTrue(press.dragging());
	}

	@Test
	void smallMoveStaysClick() {
		press.press(2, 10, false);
		press.move(10 + RowDrag.THRESHOLD);
		assertFalse(press.dragging());
		assertEquals(new RowPress.Click(2, false), press.release());
	}

	@Test
	void dragOnceStartedStaysDragging() {
		press.press(2, 10, false);
		press.move(20);
		press.move(10);
		assertTrue(press.dragging());
	}

	@Test
	void releaseAfterDragIsDrop() {
		press.press(2, 10, false);
		press.move(30);
		assertEquals(new RowPress.Drop(2), press.release());
	}

	@Test
	void releaseForgetsPress() {
		press.press(2, 10, false);
		press.move(30);
		press.release();
		assertFalse(press.held());
		assertFalse(press.dragging());
		assertEquals(-1, press.row());
	}

	@Test
	void cancelForgetsPress() {
		press.press(2, 10, false);
		press.move(30);
		press.cancel();
		assertFalse(press.held());
		assertEquals(new RowPress.None(), press.release());
	}

	@Test
	void releaseWithoutPressIsNone() {
		assertEquals(new RowPress.None(), press.release());
	}

	@Test
	void draggedIsRowOnlyWhileDragging() {
		assertEquals(-1, press.dragged());
		press.press(2, 10, false);
		assertEquals(-1, press.dragged());
		press.move(30);
		assertEquals(2, press.dragged());
	}
}
