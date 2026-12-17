package com.ravecraft.mod.core.amp;

/** The rules that turn the speakers' demand into a channel's load state. */
public final class PowerLoad {
	/** Above this demand ratio a channel clips. */
	public static final double CLIP_RATIO = 1.0;
	/** Above this demand ratio for {@link #TRIP_TICKS} ticks a channel trips its protection. */
	public static final double TRIP_RATIO = 1.5;
	/** How long the channel may stay above {@link #TRIP_RATIO} before it trips, in ticks. */
	public static final long TRIP_TICKS = 60;
	private static final double DB_PER_DECADE = 10.0;
	private static final double DECADE = 10.0;

	private PowerLoad() {
	}

	/**
	 * The load of a channel.
	 *
	 * @param demandWatts the power the speakers ask for
	 * @param availableWatts the power the channel can deliver
	 * @param tripped whether the channel's protection has tripped
	 * @return the channel's load and state
	 */
	public static ChannelLoad of(double demandWatts, double availableWatts, boolean tripped) {
		if (tripped) {
			return new ChannelLoad(0, availableWatts, LoadState.PROTECTED);
		}
		if (availableWatts == 0) {
			return ChannelLoad.NONE;
		}
		ChannelLoad load = new ChannelLoad(demandWatts, availableWatts, LoadState.NORMAL);
		return load.ratio() > CLIP_RATIO ? new ChannelLoad(demandWatts, availableWatts, LoadState.CLIPPING) : load;
	}

	/**
	 * The power a speaker asks for once the channel's gain is applied.
	 *
	 * @param watts the speaker's power at 0 dB
	 * @param gainDb the channel's gain in decibels, negative infinity when off
	 * @return the demand in watts
	 */
	public static double demand(double watts, double gainDb) {
		return gainDb == Double.NEGATIVE_INFINITY ? 0 : watts * Math.pow(DECADE, gainDb / DB_PER_DECADE);
	}
}
