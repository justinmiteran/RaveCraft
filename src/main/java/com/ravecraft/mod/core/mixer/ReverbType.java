package com.ravecraft.mod.core.mixer;

/** The reverbs of an analog table: a small room, a concert hall, or a bright metal plate. */
public enum ReverbType {
	/** A small room: short and dull. */
	ROOM("room"),
	/** A concert hall: long and warm. */
	HALL("hall"),
	/** A metal plate: dense and bright. */
	PLATE("plate");

	private final String id;

	ReverbType(String id) {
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
	 * The reverb saved under a name.
	 *
	 * @param id the saved name
	 * @return that reverb, {@link #ROOM} when unknown
	 */
	public static ReverbType byId(String id) {
		for (ReverbType type : values()) {
			if (type.id.equals(id)) {
				return type;
			}
		}
		return ROOM;
	}

	/**
	 * The reverb at a place in the list, as sent.
	 *
	 * @param index the place, clamped to the list
	 * @return that reverb
	 */
	public static ReverbType byIndex(int index) {
		return values()[Math.clamp(index, 0, values().length - 1)];
	}
}
