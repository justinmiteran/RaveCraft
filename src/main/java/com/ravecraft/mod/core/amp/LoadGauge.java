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
}
