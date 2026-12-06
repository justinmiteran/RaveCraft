package com.ravecraft.mod.core.ui;

/**
 * The scroll offset of a list of rows of equal height, in GUI pixels: wheel steps of one row, the row under a point,
 * and the step that scrolls a drag near the edges.
 */
public final class RowScroll {
	private final int rowH;
	private int offset;

	/**
	 * A list scrolled to the top.
	 *
	 * @param rowH the height of a row
	 */
	public RowScroll(int rowH) {
		this.rowH = rowH;
	}

	/**
	 * The offset from the top.
	 *
	 * @return how far the list is scrolled
	 */
	public int offset() {
		return offset;
	}

	/** Scrolls back to the top. */
	public void reset() {
		offset = 0;
	}

	/**
	 * Sets the offset as given, for a scrollbar that computed it.
	 *
	 * @param offset the new offset
	 */
	public void set(int offset) {
		this.offset = offset;
	}

	/**
	 * The furthest the list scrolls.
	 *
	 * @param rows how many rows it holds
	 * @param innerHeight the height they are shown in
	 * @return the largest offset, 0 when the rows fit
	 */
	public int max(int rows, int innerHeight) {
		return Math.max(0, rows * rowH - innerHeight);
	}

	/**
	 * Keeps the offset within {@code [0, max]}.
	 *
	 * @param max the largest offset
	 */
	public void clamp(int max) {
		offset = Math.clamp(offset, 0, max);
	}

	/**
	 * Moves the offset by {@code delta}, within {@code [0, max]}.
	 *
	 * @param delta the move, in pixels
	 * @param max the largest offset
	 */
	public void by(int delta, int max) {
		offset = Math.clamp((long) offset + delta, 0, max);
	}

	/**
	 * Scrolls one row per wheel notch, up for a positive {@code scrollY}.
	 *
	 * @param scrollY the wheel notches
	 * @param max the largest offset
	 * @return false when there is nothing to scroll
	 */
	public boolean wheel(double scrollY, int max) {
		if (max == 0) {
			return false;
		}
		by((int) -Math.round(scrollY * rowH), max);
		return true;
	}

	/**
	 * The row at {@code yInside}, a y measured from the top of the first row's place, scroll aside.
	 *
	 * @param yInside the y inside the list
	 * @param rows how many rows it holds
	 * @return the row index, or -1 when no row is there
	 */
	public int rowAt(double yInside, int rows) {
		int index = (int) Math.floor((yInside + offset) / rowH);
		return index >= 0 && index < rows ? index : -1;
	}

	/**
	 * The step a drag scrolls by with the mouse at {@code mouseY}: one row up in the first row's place, one row down in
	 * the last one's, none elsewhere.
	 *
	 * @param mouseY the mouse's y
	 * @param innerTop the top of the rows' area
	 * @param innerHeight the height of that area
	 * @return -rowH, rowH or 0
	 */
	public int autoStep(double mouseY, int innerTop, int innerHeight) {
		if (mouseY < innerTop + rowH) {
			return -rowH;
		}
		return mouseY >= innerTop + innerHeight - rowH ? rowH : 0;
	}
}
