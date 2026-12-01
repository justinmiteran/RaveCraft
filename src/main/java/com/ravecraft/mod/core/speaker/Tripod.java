package com.ravecraft.mod.core.speaker;

/** When a tripod may be raised or lowered, and why not. */
public final class Tripod {
	/** The lowest height, in blocks. */
	public static final int MIN_HEIGHT = 1;
	/** The greatest height, in blocks. */
	public static final int MAX_HEIGHT = 3;

	private Tripod() {
	}

	/** What stands on the plate. */
	public enum Load {
		/** Nothing the tripod would move. */
		NONE,
		/** One top, with no other speaker on it. */
		ONE_TOP,
		/** More than one speaker. */
		OTHER
	}

	/** The outcome of a move. */
	public enum Move {
		/** The tripod moves. */
		OK,
		/** It is already at its greatest height. */
		AT_TOP,
		/** It is already at its lowest height. */
		AT_BOTTOM,
		/** Something is in the way above. */
		BLOCKED,
		/** It moves one top at most. */
		NOT_ONE_TOP,
		/** A cable of the top would be too long. */
		CABLE_TOO_SHORT
	}

	/**
	 * Whether a tripod goes one block up.
	 *
	 * @param height its height
	 * @param load what stands on it
	 * @param freeAbove whether the cell it would reach is free
	 * @param cablesReach whether the cables of its top are long enough
	 * @return {@link Move#OK}, or why not
	 */
	public static Move raise(int height, Load load, boolean freeAbove, boolean cablesReach) {
		if (height >= MAX_HEIGHT) {
			return Move.AT_TOP;
		}
		if (load != Load.OTHER && !freeAbove) {
			return Move.BLOCKED;
		}
		return carry(load, cablesReach);
	}

	/**
	 * Whether a tripod goes one block down.
	 *
	 * @param height its height
	 * @param load what stands on it
	 * @param cablesReach whether the cables of its top are long enough
	 * @return {@link Move#OK}, or why not
	 */
	public static Move lower(int height, Load load, boolean cablesReach) {
		return height <= MIN_HEIGHT ? Move.AT_BOTTOM : carry(load, cablesReach);
	}

	private static Move carry(Load load, boolean cablesReach) {
		if (load == Load.OTHER) {
			return Move.NOT_ONE_TOP;
		}
		return cablesReach ? Move.OK : Move.CABLE_TOO_SHORT;
	}
}
