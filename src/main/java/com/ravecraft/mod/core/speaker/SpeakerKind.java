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
	/** The home bookshelf speaker: a small two-way passive-looking top. */
	BOOKSHELF("bookshelf_speaker"),
	/** The home tower speaker: a tall three-way floor speaker. */
	TOWER("tower_speaker"),
	/** The home subwoofer. */
	HOME_SUB("home_sub");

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
}
