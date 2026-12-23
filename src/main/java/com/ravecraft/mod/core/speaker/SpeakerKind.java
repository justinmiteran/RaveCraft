package com.ravecraft.mod.core.speaker;

/** The kinds of speaker, each with its own acoustic profile. */
public enum SpeakerKind {
	/** The small omnidirectional speaker. */
	PORTABLE("portable"),
	/** The large directional party speaker. */
	PARTY("party"),
	/** The rubber-coated top: mids and highs. */
	RUBBER_TOP("rubber_top"),
	/** The rubber-coated sub: lows. */
	RUBBER_SUB("rubber_sub"),
	/** The molded plastic top: mids and highs. */
	MOLDED_TOP("molded_top"),
	/** The molded plastic sub: lows. */
	MOLDED_SUB("molded_sub"),
	/** The home bookshelf speaker: a small two-way speaker. */
	BOOKSHELF("bookshelf_speaker"),
	/** The home tower speaker: a tall three-way floor speaker. */
	TOWER("tower_speaker"),
	/** The home subwoofer. */
	HOME_SUB("home_sub"),
	/** The line array: mids and highs, two modules a block, in a column. */
	LINE_ARRAY("line_array"),
	/** The festival sub: the deepest lows. */
	FESTIVAL_SUB("festival_sub");

	/** The tower's drivers sit a quarter block above its lower block's centre. */
	private static final double TOWER_LIFT = 0.25;

	private final String id;

	SpeakerKind(String id) {
		this.id = id;
	}

	/**
	 * The short name used in the settings file and in translation keys.
	 *
	 * @return the short name
	 */
	public String id() {
		return id;
	}

	/**
	 * Whether this is one of the home speakers.
	 *
	 * @return true for the bookshelf, the tower and the home sub
	 */
	public boolean isHome() {
		return this == BOOKSHELF || this == TOWER || this == HOME_SUB;
	}

	/**
	 * Whether this speaker has no amplifier inside and must be fed by an amplifier's output.
	 *
	 * @return true for the PA tops and subs
	 */
	public boolean passive() {
		return switch (this) {
			case RUBBER_TOP, RUBBER_SUB, MOLDED_TOP, MOLDED_SUB, LINE_ARRAY, FESTIVAL_SUB -> true;
			default -> false;
		};
	}

	/**
	 * How far above its block's centre the speaker's cabinet centre is, where its sound comes from.
	 *
	 * @return the lift, in blocks
	 */
	public double centreLift() {
		return this == TOWER ? TOWER_LIFT : 0;
	}
}
