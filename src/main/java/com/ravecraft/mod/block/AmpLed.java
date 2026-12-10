package com.ravecraft.mod.block;

import com.ravecraft.mod.core.amp.AmpLight;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** The block state value of an amplifier channel's LED, one per {@link AmpLight}. */
public enum AmpLed implements StringRepresentable {
	OFF,
	SIGNAL,
	CLIP,
	PROTECT;

	/**
	 * The block state value that shows {@code light}.
	 *
	 * @param light what the LED shows
	 * @return its value
	 */
	public static AmpLed of(AmpLight light) {
		return values()[light.ordinal()];
	}

	/**
	 * What this value shows.
	 *
	 * @return its light
	 */
	public AmpLight light() {
		return AmpLight.values()[ordinal()];
	}

	/**
	 * The LED's id.
	 *
	 * @return the name used in the block state
	 */
	@Override
	public String getSerializedName() {
		return name().toLowerCase(Locale.ROOT);
	}
}
