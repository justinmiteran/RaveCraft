package com.ravecraft.mod.core.ui;

/**
 * A press on a draggable list row, from the press to the release: it stays a click until the mouse moves past
 * {@link RowDrag#THRESHOLD}, then it is a drag for good. Releasing tells which of the two it was and forgets the press.
 */
public final class RowPress {
	private static final int NONE = -1;

	private int row = NONE;
	private double pressY;
	private boolean doubleClick;
	private boolean dragging;

	/** What a release turned out to be. */
	public sealed interface Release permits None, Click, Drop {
	}

	/** Nothing was pressed. */
	public record None() implements Release {
	}

	/**
	 * The press never moved far enough: a click on {@code row}.
	 *
	 * @param row the row pressed
	 * @param doubleClick whether the press was a double click
	 */
	public record Click(int row, boolean doubleClick) implements Release {
	}

	/**
	 * The press became a drag of {@code row}, now dropped.
	 *
	 * @param row the row dragged
	 */
	public record Drop(int row) implements Release {
	}

	/**
	 * Starts a press on {@code row} at {@code y}, forgetting any earlier one.
	 *
	 * @param row the row pressed
	 * @param y where the press began
	 * @param doubleClick whether it is a double click
	 */
	public void press(int row, double y, boolean doubleClick) {
		this.row = row;
		this.pressY = y;
		this.doubleClick = doubleClick;
		this.dragging = false;
	}

	/**
	 * The mouse moved to {@code y} while pressed: past the threshold, the press becomes a drag.
	 *
	 * @param y the mouse's y now
	 */
	public void move(double y) {
		dragging |= held() && RowDrag.started(pressY, y);
	}

	/** Forgets the press without a click or a drop. */
	public void cancel() {
		row = NONE;
		dragging = false;
	}

	/**
	 * Ends the press and forgets it.
	 *
	 * @return a drop after a drag, a click otherwise, or none when nothing was pressed
	 */
	public Release release() {
		if (!held()) {
			return new None();
		}
		Release release = dragging ? new Drop(row) : new Click(row, doubleClick);
		cancel();
		return release;
	}

	/**
	 * Whether a row is pressed.
	 *
	 * @return true between a press and its release or cancel
	 */
	public boolean held() {
		return row != NONE;
	}

	/**
	 * Whether the press has become a drag.
	 *
	 * @return true once the mouse moved past the threshold
	 */
	public boolean dragging() {
		return dragging;
	}

	/**
	 * The row being dragged.
	 *
	 * @return its index, or -1 when no press has become a drag
	 */
	public int dragged() {
		return dragging ? row : NONE;
	}

	/**
	 * The row pressed.
	 *
	 * @return its index, or -1 when nothing is pressed
	 */
	public int row() {
		return row;
	}
}
