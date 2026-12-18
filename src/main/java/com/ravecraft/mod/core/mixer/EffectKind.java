package com.ravecraft.mod.core.mixer;

/** What an effect of a digital mixer does. */
public enum EffectKind {
	/** The sound of a place. */
	REVERB("reverb"),
	/** Echoes in time with the music. */
	DELAY("delay");

	private final String id;

	EffectKind(String id) {
		this.id = id;
	}

	/**
	 * Its saved name.
	 *
	 * @return the id
	 */
	public String id() {
		return id;
	}

	/**
	 * The kind saved under a name.
	 *
	 * @param id the saved name
	 * @return that kind, {@link #REVERB} when unknown
	 */
	public static EffectKind byId(String id) {
		return DELAY.id.equals(id) ? DELAY : REVERB;
	}

	/**
	 * The kind at a place in the list, as sent.
	 *
	 * @param index the place, clamped to the list
	 * @return that kind
	 */
	public static EffectKind byIndex(int index) {
		return values()[Math.clamp(index, 0, values().length - 1)];
	}
}
