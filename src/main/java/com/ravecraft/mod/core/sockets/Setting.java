package com.ravecraft.mod.core.sockets;

import java.util.Locale;

/** The setting of the block, shown as a badge in the popup's title. */
public enum Setting {
	STEREO, MONO, PARALLEL, BRIDGED;

	/**
	 * The name used in translation keys.
	 *
	 * @return the lowercase name
	 */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}
}
