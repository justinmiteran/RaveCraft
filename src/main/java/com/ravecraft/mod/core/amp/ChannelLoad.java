package com.ravecraft.mod.core.amp;

/**
 * What one amplifier channel is asked to deliver against what it can.
 *
 * @param demandWatts the power the connected speakers ask for
 * @param availableWatts the power the channel can deliver
 * @param state how hard the channel is driven
 */
public record ChannelLoad(double demandWatts, double availableWatts, LoadState state) {
	/** A channel with no power to deliver and nothing to say about it. */
	public static final ChannelLoad NONE = new ChannelLoad(0, 0, LoadState.NORMAL);

	/**
	 * The demand relative to what the channel can deliver.
	 *
	 * @return demand divided by available power, 0 when nothing is available
	 */
	public double ratio() {
		return availableWatts == 0 ? 0 : demandWatts / availableWatts;
	}
}
