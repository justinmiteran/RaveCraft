package com.ravecraft.mod.core.mixer;

/**
 * A row of bars, one for each level of a page, in fixed groups that the wheels under it take one at a time.
 *
 * @param count how many bars
 * @param width the row's width, in pixels
 */
public record LevelGroups(int count, int width) {
	/** The bars of a group: as many as there are wheels. */
	public static final int SIZE = 6;
	/** Up to this many bars, each has room for a whole name. */
	private static final int WIDE = 9;
	private static final int WIDE_PITCH = 44;
	/** Up to this many bars, each has room for a short name. */
	private static final int NEAR = 18;
	private static final int NEAR_PITCH = 23;
	private static final int CLOSE_PITCH = 17;

	/**
	 * How many groups the bars make.
	 *
	 * @return the groups, the last one maybe smaller
	 */
	public int groups() {
		return Math.ceilDiv(count, SIZE);
	}

	/**
	 * The group of a bar.
	 *
	 * @param level the bar, from 0
	 * @return its group, from 0
	 */
	public int of(int level) {
		return level / SIZE;
	}

	/**
	 * The first bar of a group.
	 *
	 * @param group the group, from 0
	 * @return the bar, from 0
	 */
	public int first(int group) {
		return group * SIZE;
	}

	/**
	 * How many bars a group has.
	 *
	 * @param group the group, from 0
	 * @return its bars
	 */
	public int size(int group) {
		return Math.min(SIZE, count - first(group));
	}

	/**
	 * A group that exists: the last one when the table has lost the one asked for.
	 *
	 * @param group the group asked for
	 * @return the group to show
	 */
	public int settle(int group) {
		return Math.clamp(group, 0, groups() - 1);
	}

	/**
	 * From one bar to the next, closer when there are many.
	 *
	 * @return the pitch, in pixels
	 */
	public int pitch() {
		if (count <= WIDE) {
			return WIDE_PITCH;
		}
		return count <= NEAR ? NEAR_PITCH : CLOSE_PITCH;
	}

	/**
	 * Where the first bar's cell starts, the row being centred.
	 *
	 * @return its left edge, in pixels
	 */
	public int left() {
		return (width - pitch() * count) / 2;
	}

	/**
	 * The bar at a place of the row.
	 *
	 * @param x the place, in pixels from the row's left edge
	 * @return the bar, or -1 beside them
	 */
	public int at(double x) {
		int bar = (int) Math.floor((x - left()) / pitch());
		return bar >= 0 && bar < count ? bar : -1;
	}
}
