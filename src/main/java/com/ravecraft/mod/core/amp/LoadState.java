package com.ravecraft.mod.core.amp;

import java.util.Locale;

/** How hard an amplifier channel is driven. */
public enum LoadState {
	NORMAL,
	CLIPPING,
	PROTECTED;

	/**
	 * The state's stable name, used in translations and textures.
	 *
	 * @return the lowercase id
	 */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}
}
