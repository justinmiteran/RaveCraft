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
	FESTIVAL_SUB("festival_sub"),
	/** The rave sub: a wooden cabinet two blocks wide. */
	RAVE_SUB("rave_sub"),
	/** The rave mid. */
	RAVE_MID("rave_mid"),
	/** The rave high: two blocks wide, half a block high. */
	RAVE_HIGH("rave_high");

	/** The tower's drivers sit a quarter block above its lower block's centre. */
	private static final double TOWER_LIFT = 0.25;
	/** The rave high fills the lower half of its blocks. */
	private static final double RAVE_HIGH_LIFT = -0.25;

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
	 * Whether this is one of the rave speakers.
	 *
	 * @return true for the rave sub, mid and high
	 */
	public boolean isRave() {
		return this == RAVE_SUB || this == RAVE_MID || this == RAVE_HIGH;
	}

	/**
	 * Whether this speaker is two blocks wide.
	 *
	 * @return true for the rave sub and the rave high
	 */
	public boolean isWide() {
		return this == RAVE_SUB || this == RAVE_HIGH;
	}

	/**
	 * Whether this speaker has no amplifier inside and must be fed by an amplifier's output.
	 *
	 * @return true for the PA and rave speakers
	 */
	public boolean passive() {
		return switch (this) {
			case RUBBER_TOP, RUBBER_SUB, MOLDED_TOP, MOLDED_SUB, LINE_ARRAY, FESTIVAL_SUB -> true;
			default -> isRave();
		};
	}

	/**
	 * How far above its block's centre the speaker's cabinet centre is, where its sound comes from.
	 *
	 * @return the lift, in blocks, negative when the centre is lower
	 */
	public double centreLift() {
		return switch (this) {
			case TOWER -> TOWER_LIFT;
			case RAVE_HIGH -> RAVE_HIGH_LIFT;
			default -> 0;
		};
	}
}
