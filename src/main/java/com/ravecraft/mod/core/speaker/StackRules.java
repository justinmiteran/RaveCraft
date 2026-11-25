package com.ravecraft.mod.core.speaker;

/** What a linked speaker may stand on: a sub goes on the floor or on a sub, a top goes on anything solid. */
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
		return switch (below) {
			case GROUND, SUB -> true;
			case TOP, STAND -> !isSub(kind);
			case NONE -> false;
		};
	}

	/**
	 * Whether a speaker is a sub.
	 *
	 * @param kind the kind of speaker
	 * @return true for a sub
	 */
	public static boolean isSub(SpeakerKind kind) {
		return kind == SpeakerKind.RUBBER_SUB || kind == SpeakerKind.MOLDED_SUB;
	}
}
