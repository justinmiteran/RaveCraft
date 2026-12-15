package com.ravecraft.mod.core.amp;

/**
 * The level meter of an amplifier channel: the music's level scaled by the channel's load. Within the channel's power
 * it stays below the red, and it reaches the red only when the music is loud enough to really clip the channel,
 * whatever the gain. A channel with no known load falls back to its gain.
 */
public final class AmpMeter {
	private AmpMeter() {
	}

	/**
	 * How many segments of a channel's meter light up.
	 *
	 * @param load the channel's load
	 * @param gain the channel's gain
	 * @param signal whether a signal reaches the channel
	 * @param level the music's peak at this instant, from 0 to 1
	 * @param segments the meter's segment count
	 * @param redFrom the index of the first red segment
	 * @return 0 when silent, every segment when the music clips, otherwise at least 1 and below the red
	 */
	public static int litSegments(ChannelLoad load, int gain, boolean signal, double level, int segments, int redFrom) {
		if (!signal || gain <= AmpSettings.GAIN_OFF || load.state() == LoadState.PROTECTED) {
			return 0;
		}
		if (load.availableWatts() == 0 || load.demandWatts() == 0) {
			return GainScale.litSegments(gain, true, level, segments);
		}
		double demand = Math.clamp(level, 0.0, 1.0) * load.ratio();
		if (demand > PowerLoad.CLIP_RATIO) {
			return segments;
		}
		return Math.max(1, (int) Math.round(demand * (redFrom - 1)));
	}
}
