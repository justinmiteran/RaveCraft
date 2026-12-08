package com.ravecraft.mod.client.screen.widget;

import com.ravecraft.mod.core.ui.RowScroll;
import com.ravecraft.mod.core.ui.Scrollbar;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

/**
 * The scrolling of a {@link RowList}: its offset, the wheel, the thin scrollbar along its right edge, and the scrolling
 * of a drag held near the top or bottom edge, one row at most every {@link #AUTO_SCROLL_MS}.
 */
final class ListScrolling {
	private static final int BAR_W = 2;
	private static final long AUTO_SCROLL_MS = 100;

	private final int rowH;
	private final RowScroll scroll;
	private final Scrollbar bar = new Scrollbar();
	private long lastAutoScroll;

	/**
	 * The scrolling of a list of rows {@code rowH} high, at the top.
	 *
	 * @param rowH the row height
	 */
	ListScrolling(int rowH) {
		this.rowH = rowH;
		this.scroll = new RowScroll(rowH);
	}

	/**
	 * Where the rows are shown and how many there are.
	 *
	 * @param left the list's left edge
	 * @param right the list's right edge
	 * @param top the top of the rows' area
	 * @param height the height of that area
	 * @param rows how many rows the list holds
	 */
	record View(int left, int right, int top, int height, int rows) {
		/**
		 * Whether {@code (x, y)} is inside the list, within its border and the rows' area.
		 *
		 * @param x the mouse's x
		 * @param y the mouse's y
		 * @return true inside
		 */
		boolean contains(double x, double y) {
			return x >= left + 1 && x < right - 1 && within(y);
		}

		private int barX() {
			return right - RowList.PAD - BAR_W;
		}

		private boolean within(double y) {
			return y >= top && y < top + height;
		}
	}

	/**
	 * How far the list is scrolled.
	 *
	 * @return the offset, in GUI pixels
	 */
	int offset() {
		return scroll.offset();
	}

	/** Scrolls back to the top. */
	void reset() {
		scroll.reset();
	}

	/**
	 * Whether the rows overflow, so that the list scrolls and shows its scrollbar.
	 *
	 * @param view the list's view
	 * @return true when there is something to scroll
	 */
	boolean scrolls(View view) {
		return max(view) > 0;
	}

	/**
	 * The right edge of the rows: left of the scrollbar when there is one.
	 *
	 * @param view the list's view
	 * @return the rows' right edge
	 */
	int rowRight(View view) {
		return view.right() - RowList.PAD - (scrolls(view) ? BAR_W + 1 : 0);
	}

	/**
	 * The row at {@code y}, scroll counted.
	 *
	 * @param y a y within the rows' area
	 * @param view the list's view
	 * @return the row index, or -1 when no row is there
	 */
	int rowAt(double y, View view) {
		return scroll.rowAt(y - view.top(), view.rows());
	}

	/**
	 * A press at {@code (x, y)}: on the scrollbar, it jumps or grabs the thumb.
	 *
	 * @param x the mouse's x
	 * @param y the mouse's y
	 * @param view the list's view
	 * @return true when the press landed on the scrollbar
	 */
	boolean press(double x, double y, View view) {
		if (!hits(x, y, view)) {
			return false;
		}
		scroll.set(bar.press(y, view.top(), view.height(), view.rows() * rowH, scroll.offset()));
		return true;
	}

	/**
	 * The mouse dragged to {@code y}: moves the thumb if it is held.
	 *
	 * @param y the mouse's y
	 * @param view the list's view
	 * @return true when the thumb is held
	 */
	boolean drag(double y, View view) {
		if (!bar.dragging()) {
			return false;
		}
		scroll.set(bar.drag(y, view.top(), view.height(), view.rows() * rowH));
		return true;
	}

	/** Lets go of the thumb. */
	void release() {
		bar.release();
	}

	/**
	 * Scrolls one row per wheel notch.
	 *
	 * @param scrollY the wheel notches, up when positive
	 * @param view the list's view
	 * @return false when there is nothing to scroll
	 */
	boolean wheel(double scrollY, View view) {
		return scroll.wheel(scrollY, max(view));
	}

	/**
	 * Keeps the offset within the rows, for rows that changed.
	 *
	 * @param view the list's view
	 */
	void clamp(View view) {
		scroll.clamp(max(view));
	}

	/**
	 * Scrolls a drag held in the first or last row's place by one row, at most every {@link #AUTO_SCROLL_MS}.
	 *
	 * @param mouseY the mouse's y
	 * @param view the list's view
	 */
	void autoScroll(double mouseY, View view) {
		long now = Util.getMillis();
		if (now - lastAutoScroll < AUTO_SCROLL_MS) {
			return;
		}
		int step = scroll.autoStep(mouseY, view.top(), view.height());
		if (step != 0) {
			scroll.by(step, max(view));
			lastAutoScroll = now;
		}
	}

	/**
	 * Draws the scrollbar when the rows overflow, lit while held or under the mouse.
	 *
	 * @param graphics where to draw
	 * @param view the list's view
	 * @param hovered whether the mouse is over the list
	 * @param mouseX the mouse's x
	 * @param mouseY the mouse's y
	 */
	void draw(GuiGraphicsExtractor graphics, View view, boolean hovered, int mouseX, int mouseY) {
		if (scrolls(view)) {
			ScrollbarView.draw(graphics, new ScrollbarView.Track(view.barX(), view.top(), view.height()),
					view.rows() * rowH, scroll.offset(), bar.dragging() || hovered && hits(mouseX, mouseY, view));
		}
	}

	private int max(View view) {
		return scroll.max(view.rows(), view.height());
	}

	/** True when {@code (x, y)} is on the scrollbar while there is something to scroll. */
	private boolean hits(double x, double y, View view) {
		return scrolls(view) && Scrollbar.hits(x, view.barX(), view.right()) && view.within(y);
	}
}
