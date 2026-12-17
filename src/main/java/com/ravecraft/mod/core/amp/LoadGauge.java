package com.ravecraft.mod.core.amp;

/** How the load gauge of an amplifier channel reads: within power, over it, past the trip level, or tripped. */
public enum LoadGauge {
	GOOD,
	HOT,
	OVER,
	PROTECTED;

	/**
	 * The gauge of a channel: good up to its power, hot up to {@link PowerLoad#TRIP_RATIO}, over beyond.
	 *
	 * @param load the channel's load
	 * @return how its gauge reads
	 */
	public static LoadGauge of(ChannelLoad load) {
		if (load.state() == LoadState.PROTECTED) {
			return PROTECTED;
		}
		if (load.ratio() <= PowerLoad.CLIP_RATIO) {
			return GOOD;
		}
		return load.ratio() <= PowerLoad.TRIP_RATIO ? HOT : OVER;
	}

	/**
	 * Whether a gauge has a reading to show: not for a channel with no power behind it, unless it tripped.
	 *
	 * @param load the channel's load
	 * @return true to show the reading
	 */
	public static boolean shown(ChannelLoad load) {
		return load.availableWatts() != 0 || of(load) == PROTECTED;
	}
}
