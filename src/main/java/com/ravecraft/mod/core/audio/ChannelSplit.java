package com.ravecraft.mod.core.audio;

import com.ravecraft.mod.core.speaker.OutputChannel;

/** Takes the channel one speaker output plays out of interleaved PCM. */
public final class ChannelSplit {
	private ChannelSplit() {
	}

	/**
	 * Extracts one channel, or the mean of all of them, as mono PCM.
	 *
	 * @param pcm interleaved 16-bit little-endian PCM
	 * @param channels the channels per frame
	 * @param channel the channel to take; an index past the last channel falls back to the last one
	 * @return mono PCM, one sample per frame
	 */
	public static byte[] take(byte[] pcm, int channels, OutputChannel channel) {
		if (channel.index() < 0 || channels <= 1) {
			return Pcm16.downmixToMono(pcm, pcm.length, channels);
		}
		int pick = Math.min(channel.index(), channels - 1);
		int frameBytes = channels * Pcm16.SAMPLE_BYTES;
		byte[] out = new byte[pcm.length / frameBytes * Pcm16.SAMPLE_BYTES];
		for (int frame = 0; frame * Pcm16.SAMPLE_BYTES < out.length; frame++) {
			Pcm16.put(out, frame * Pcm16.SAMPLE_BYTES, Pcm16.sampleAt(pcm, frame * frameBytes + pick * Pcm16.SAMPLE_BYTES));
		}
		return out;
	}
}
