package com.ravecraft.mod.block;

import com.ravecraft.mod.core.amp.LoadState;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** What the LED of an amplifier channel shows: nothing, a signal, clipping or a tripped protection. */
public enum AmpLed implements StringRepresentable {
	OFF,
	SIGNAL,
	CLIP,
	PROTECT;

	/**
	 * The LED of a channel.
	 *
	 * @param on whether the amplifier is on
	 * @param state how hard the channel is driven
	 * @param signal whether the channel's input gets a playing signal
	 * @return what the LED shows
	 */
	public static AmpLed of(boolean on, LoadState state, boolean signal) {
		if (!on) {
			return OFF;
		}
		return switch (state) {
			case PROTECTED -> PROTECT;
			case CLIPPING -> CLIP;
			case NORMAL -> signal ? SIGNAL : OFF;
		};
	}

	/**
	 * Whether the channel's input gets a signal that goes through: a signal or clipping.
	 *
	 * @return true for {@link #SIGNAL} and {@link #CLIP}
	 */
	public boolean sounds() {
		return this == SIGNAL || this == CLIP;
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
