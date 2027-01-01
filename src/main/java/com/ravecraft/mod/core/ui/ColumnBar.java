package com.ravecraft.mod.core.ui;

/**
 * The bar under columns that do not all fit: a {@link Scrollbar} laid flat, which moves a whole column at a time. Keeps
 * only whether its thumb is held, and where.
 */
public final class ColumnBar {
	private final Scrollbar bar = new Scrollbar();

	/**
	 * The bar and the columns it stands for.
	 *
	 * @param x the bar's left edge
	 * @param w the bar's width
	 * @param total how many columns there are
	 * @param shown how many are on screen
	 * @param first the first one on screen
	 */
	public record View(int x, int w, int total, int shown, int first) {
		/**
		 * Whether some columns are off screen: without that, there is no bar.
		 *
		 * @return true when there is something to scroll
		 */
		public boolean scrolls() {
			return total > shown;
		}

		/**
		 * The thumb's width.
		 *
		 * @return its width, in pixels
		 */
		public int thumbW() {
			return Scrollbar.thumbHeight(w, content());
		}

		/**
		 * The thumb's left edge.
		 *
		 * @return its x
		 */
		public int thumbX() {
			return Scrollbar.thumbTop(x, w, content(), scroll());
		}

		/** The width every column would take at the bar's scale. */
		private int content() {
			return Math.ceilDiv(w * total, shown);
		}

		private int scroll() {
			return first * (content() - w) / (total - shown);
		}

		/** The column nearest to a scroll in pixels. */
		private int column(int scroll) {
			return (int) Math.round((double) scroll * (total - shown) / (content() - w));
		}
	}

	/**
	 * Takes hold of the thumb from a press on the bar; beside the thumb, it first comes under the mouse.
	 *
	 * @param mouseX the mouse's x
	 * @param view the bar, which scrolls
	 * @return the first column to show
	 */
	public int press(double mouseX, View view) {
		return view.column(bar.press(mouseX, view.x(), view.w(), view.content(), view.scroll()));
	}

	/**
	 * Moves the held thumb under the mouse.
	 *
	 * @param mouseX the mouse's x
	 * @param view the bar
	 * @return the first column to show
	 */
	public int drag(double mouseX, View view) {
		return view.scrolls() ? view.column(bar.drag(mouseX, view.x(), view.w(), view.content())) : 0;
	}

	/**
	 * Whether the thumb is held.
	 *
	 * @return true while dragging
	 */
	public boolean dragging() {
		return bar.dragging();
	}

	/** Lets go of the thumb. */
	public void release() {
		bar.release();
	}
}
