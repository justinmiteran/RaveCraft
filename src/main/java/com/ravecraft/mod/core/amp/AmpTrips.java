package com.ravecraft.mod.core.amp;

import java.util.ArrayList;
import java.util.List;

/**
 * Which channels of an amplifier have tripped their protection.
 *
 * @param channels whether each channel, A to D, has tripped; always {@link AmpSettings#MAX_CHANNELS} long
 */
public record AmpTrips(List<Boolean> channels) {
	/** Nothing has tripped. */
	public static final AmpTrips NONE = new AmpTrips(List.of());

	/** Pads with untripped channels and truncates to {@link AmpSettings#MAX_CHANNELS}. */
	public AmpTrips {
		List<Boolean> fixed = new ArrayList<>(AmpSettings.MAX_CHANNELS);
		for (int i = 0; i < AmpSettings.MAX_CHANNELS; i++) {
			fixed.add(i < channels.size() && channels.get(i));
		}
		channels = List.copyOf(fixed);
	}

	/**
	 * Whether a channel has tripped.
	 *
	 * @param channel 0 for channel A to 3 for D
	 * @return true when it has tripped
	 */
	public boolean channel(int channel) {
		return channels.get(channel);
	}

	/**
	 * These trips, with one more channel tripped.
	 *
	 * @param channel 0 for channel A to 3 for D
	 * @return the new trips
	 */
	public AmpTrips with(int channel) {
		List<Boolean> changed = new ArrayList<>(channels);
		changed.set(channel, true);
		return new AmpTrips(changed);
	}
}
