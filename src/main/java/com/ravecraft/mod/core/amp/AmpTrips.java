package com.ravecraft.mod.core.amp;

/**
 * Which channels of an amplifier have tripped their protection.
 *
 * @param a whether channel A has tripped
 * @param b whether channel B has tripped
 */
public record AmpTrips(boolean a, boolean b) {
	/** Nothing has tripped. */
	public static final AmpTrips NONE = new AmpTrips(false, false);

	/**
	 * Whether a channel has tripped.
	 *
	 * @param channel 0 for channel A, 1 for channel B
	 * @return true when it has tripped
	 */
	public boolean channel(int channel) {
		return channel == 0 ? a : b;
	}

	/**
	 * These trips, with one more channel tripped.
	 *
	 * @param channel 0 for channel A, 1 for channel B
	 * @return the new trips
	 */
	public AmpTrips with(int channel) {
		return channel == 0 ? new AmpTrips(true, b) : new AmpTrips(a, true);
	}
}
