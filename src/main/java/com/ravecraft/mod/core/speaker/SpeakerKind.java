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
	MOLDED_SUB("molded_sub");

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
}
