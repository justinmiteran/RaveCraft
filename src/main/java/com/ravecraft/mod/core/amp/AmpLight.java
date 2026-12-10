package com.ravecraft.mod.core.amp;

/** What the LED of an amplifier channel shows: nothing, a signal, clipping or a tripped protection. */
public enum AmpLight {
	OFF,
	SIGNAL,
	CLIP,
	PROTECT;

	/**
	 * The LED of a channel: dark when the amplifier is off, then its protection, its clipping, its signal.
	 *
	 * @param on whether the amplifier is on
	 * @param trips which channels of the amplifier tripped
	 * @param channel 0 for channel A, 1 for channel B
	 * @param state how hard the channel is driven
	 * @param signal whether the channel's input gets a playing signal
	 * @return what the LED shows
	 */
	public static AmpLight of(boolean on, AmpTrips trips, int channel, LoadState state, boolean signal) {
		if (!on) {
			return OFF;
		}
		if (trips.channel(channel)) {
			return PROTECT;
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
}
