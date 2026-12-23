package com.ravecraft.mod.core.speaker;

/** When a chain hoist may move its column one block, and why not. */
public final class HoistRules {
	/** The most blocks of chain a motor lets out. */
	public static final int MAX_CHAIN = 16;

	private HoistRules() {
	}

	/** The outcome of a step, the refusals in the order they are checked. */
	public enum Move {
		/** The column moves. */
		OK,
		/** No bumper hangs from the chain. */
		EMPTY,
		/** The column is already against the motor. */
		AT_TOP,
		/** The whole chain is out. */
		CHAIN_OUT,
		/** Something is in the way. */
		BLOCKED,
		/** A cable is clipped on a block of the column. */
		CLIPPED,
		/** A cable would be too long. {@link #step} never says it: the cables are checked for all hoists at once. */
		CABLE_TOO_SHORT
	}

	/**
	 * What hangs from a motor.
	 *
	 * @param chain how many blocks of chain are out
	 * @param loaded whether a bumper hangs from it
	 * @param free whether every block the column would enter is free
	 * @param clipped whether a clip is held by one of the blocks of the column
	 */
	public record Column(int chain, boolean loaded, boolean free, boolean clipped) {
	}

	/**
	 * Whether a column may go one block up or down, cables left aside.
	 *
	 * @param column what hangs from the motor
	 * @param down true to lower it, false to raise it
	 * @return {@link Move#OK}, or the first reason against it in the order of {@link Move}
	 */
	public static Move step(Column column, boolean down) {
		if (!column.loaded()) {
			return Move.EMPTY;
		}
		if (down ? column.chain() >= MAX_CHAIN : column.chain() == 0) {
			return down ? Move.CHAIN_OUT : Move.AT_TOP;
		}
		if (!column.free()) {
			return Move.BLOCKED;
		}
		return column.clipped() ? Move.CLIPPED : Move.OK;
	}
}
