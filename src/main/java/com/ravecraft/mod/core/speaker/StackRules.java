package com.ravecraft.mod.core.speaker;

/**
 * What a linked speaker may stand on: a sub goes on the floor or on a sub, a top goes on anything solid, a line array
 * speaker only on a festival sub or on another line array speaker. The rave speakers are too heavy for a stand.
 */
public final class StackRules {
	private StackRules() {
	}

	/** What the block under a speaker is. */
	public enum Support {
		/** An ordinary block that holds something up at its centre. */
		GROUND,
		/** A linked top. */
		TOP,
		/** A linked sub. */
		SUB,
		/** A festival sub: a sub that also takes line array speakers. */
		FESTIVAL_SUB,
		/** A line array speaker: a top that also takes other line array speakers. */
		LINE_ARRAY,
		/** A truss, or the plate of a tripod. */
		STAND,
		/** Nothing to stand on. */
		NONE
	}

	/**
	 * Whether a speaker may stand on what is below it.
	 *
	 * @param kind the speaker to place
	 * @param below what it would stand on
	 * @return true when it may stand there
	 */
	public static boolean accepts(SpeakerKind kind, Support below) {
		if (kind == SpeakerKind.LINE_ARRAY) {
			return below == Support.FESTIVAL_SUB || below == Support.LINE_ARRAY;
		}
		if (groundOnly(kind)) {
			return below == Support.GROUND;
		}
		return kind == SpeakerKind.BOOKSHELF ? below != Support.NONE : acceptsPa(kind, below);
	}

	/**
	 * Whether a speaker stands only on the ground.
	 *
	 * @param kind the kind of speaker
	 * @return true for the tower and the home sub
	 */
	public static boolean groundOnly(SpeakerKind kind) {
		return kind == SpeakerKind.TOWER || kind == SpeakerKind.HOME_SUB;
	}

	private static boolean acceptsPa(SpeakerKind kind, Support below) {
		return switch (below) {
			case GROUND, SUB, FESTIVAL_SUB -> true;
			case TOP -> !isSub(kind);
			case STAND, LINE_ARRAY -> !isSub(kind) && !kind.isRave();
			case NONE -> false;
		};
	}

	/**
	 * What a speaker offers to the one standing on it. Nothing stands on a home speaker nor on the rave high.
	 *
	 * @param kind the speaker underneath
	 * @return {@code SUB} for a PA sub, {@code TOP} for a PA top, {@code NONE} for a home speaker and the rave high;
	 *     the festival sub and the line array speaker offer their own
	 */
	public static Support supportOf(SpeakerKind kind) {
		if (kind.isHome()) {
			return Support.NONE;
		}
		return switch (kind) {
			case FESTIVAL_SUB -> Support.FESTIVAL_SUB;
			case LINE_ARRAY -> Support.LINE_ARRAY;
			case RAVE_HIGH -> Support.NONE;
			default -> isSub(kind) ? Support.SUB : Support.TOP;
		};
	}

	/**
	 * Whether a speaker is a sub.
	 *
	 * @param kind the kind of speaker
	 * @return true for a sub
	 */
	public static boolean isSub(SpeakerKind kind) {
		return switch (kind) {
			case RUBBER_SUB, MOLDED_SUB, HOME_SUB, FESTIVAL_SUB, RAVE_SUB -> true;
			default -> false;
		};
	}
}
