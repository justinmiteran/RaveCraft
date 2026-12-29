package com.ravecraft.mod.core.speaker;

/** How line array speakers make a column: where one goes and how many there may be. */
public final class ColumnRules {
	/** The most speakers a column holds, hanging or on the ground. */
	public static final int MAX_BLOCKS = 8;
	/** The place of a speaker standing on the ground; hanging ones have 1 to {@link #MAX_BLOCKS}. */
	public static final int GROUND = 0;

	private ColumnRules() {
	}

	/** The answer to where a new speaker goes. */
	public sealed interface Spot {
	}

	/**
	 * The speaker may be placed.
	 *
	 * @param place the place it takes for good
	 */
	public record At(int place) implements Spot {
	}

	/** Why a speaker may not be placed. */
	public enum Refusal implements Spot {
		/** Nothing holds it from above or takes it from below. */
		NO_SUPPORT,
		/** The column has its {@link #MAX_BLOCKS} speakers. */
		FULL
	}

	/**
	 * Where a new speaker goes. Hanging wins over standing when both are possible.
	 *
	 * @param held what is above: -1 nothing that holds a speaker, 0 a bumper, 1 to 8 a hanging speaker of that place
	 * @param stacked what is below: -1 nothing that takes a speaker, 0 a festival sub, n for n speakers on a sub
	 * @return its place, or why there is none
	 */
	public static Spot spot(int held, int stacked) {
		if (held >= 0 && (held < MAX_BLOCKS || stacked < 0)) {
			return held < MAX_BLOCKS ? new At(held + 1) : Refusal.FULL;
		}
		if (stacked >= 0) {
			return stacked < MAX_BLOCKS ? new At(GROUND) : Refusal.FULL;
		}
		return Refusal.NO_SUPPORT;
	}
}
