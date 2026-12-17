package com.ravecraft.mod.core.amp;

/**
 * The level meter of an amplifier channel. No sound level reaches the client, so the meter follows the channel's load
 * moved by a fixed wave: within the channel's power it stays below the red, and it reaches the red only while the
 * channel really clips, whatever the gain. A channel with no known load falls back to its gain.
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
	 * @param wave the music's level at this instant, from 0 to 1
	 * @param segments the meter's segment count
	 * @param redFrom the index of the first red segment
	 * @return 0 when silent, every segment while clipping, otherwise at least 1 and below the red
	 */
	public static int litSegments(ChannelLoad load, int gain, boolean signal, double wave, int segments, int redFrom) {
		if (!signal || gain <= AmpSettings.GAIN_OFF || load.state() == LoadState.PROTECTED) {
			return 0;
		}
		if (load.availableWatts() == 0 || load.demandWatts() == 0) {
			return GainScale.litSegments(gain, true, wave, segments);
		}
		if (load.ratio() > PowerLoad.CLIP_RATIO) {
			return segments;
		}
		return Math.max(1, (int) Math.round(Math.clamp(wave, 0.0, 1.0) * load.ratio() * (redFrom - 1)));
	}
}
