package com.ravecraft.mod.core.audio.stream;

/** Resamples interleaved samples to {@link com.ravecraft.mod.core.audio.StreamFormat#SAMPLE_RATE}, one {@link LinearResampler} per channel. */
public final class InterleavedResampler {
	private final LinearResampler[] channels;

	/**
	 * Creates a resampler.
	 *
	 * @param fromRate the input sample rate, positive
	 * @param channelCount the channels interleaved in the input, at least 1
	 */
	public InterleavedResampler(int fromRate, int channelCount) {
		channels = new LinearResampler[channelCount];
		for (int c = 0; c < channelCount; c++) {
			channels[c] = new LinearResampler(fromRate);
		}
	}

	/**
	 * Resamples the next block.
	 *
	 * @param in the interleaved input samples
	 * @param length the samples of {@code in} to read, a multiple of the channel count
	 * @return the interleaved output samples
	 */
	public short[] process(short[] in, int length) {
		int count = channels.length;
		int frames = length / count;
		short[][] out = new short[count][];
		for (int c = 0; c < count; c++) {
			short[] one = new short[frames];
			for (int i = 0; i < frames; i++) {
				one[i] = in[i * count + c];
			}
			out[c] = channels[c].process(one, frames);
		}
		short[] mixed = new short[out[0].length * count];
		for (int c = 0; c < count; c++) {
			for (int i = 0; i < out[c].length; i++) {
				mixed[i * count + c] = out[c][i];
			}
		}
		return mixed;
	}
}
