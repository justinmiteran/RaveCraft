package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.audio.Pcm16;
import com.ravecraft.mod.core.speaker.OutputChannel;
import java.util.Arrays;

/**
 * A stereo bus: blocks of 16-bit PCM are added into a left and a right side as float samples, each at its gain,
 * and each speaker output takes the side it plays, or their mean. Its buffers are allocated once, so the audio
 * thread can clear and fill it every block without allocating.
 */
public final class MixBus {
	/** A 16-bit sample of this value is full scale. */
	private static final float SAMPLE_SCALE = 32768f;
	private static final int STEREO = 2;

	private final float[] left;
	private final float[] right;
	/** The frames of the longest block added since the last clear. */
	private int filled;

	/**
	 * A silent bus.
	 *
	 * @param frames how many frames it holds
	 */
	public MixBus(int frames) {
		left = new float[frames];
		right = new float[frames];
	}

	/** Silences both sides. */
	public void clear() {
		Arrays.fill(left, 0, filled, 0f);
		Arrays.fill(right, 0, filled, 0f);
		filled = 0;
	}

	/**
	 * Adds a block; a mono block goes to both sides.
	 *
	 * @param pcm interleaved 16-bit little-endian PCM
	 * @param channels its channels per frame, 1 or 2
	 * @param gain the amplitude it is added at
	 * @throws IllegalArgumentException for more than 2 channels, or more frames than the bus holds
	 */
	public void add(byte[] pcm, int channels, double gain) {
		add(pcm, channels, gain, gain);
	}

	/**
	 * Adds a block at a gain that moves across it; a mono block goes to both sides.
	 *
	 * @param pcm interleaved 16-bit little-endian PCM
	 * @param channels its channels per frame, 1 or 2
	 * @param from the amplitude of its first frame
	 * @param to the amplitude of its last frame
	 * @throws IllegalArgumentException for more than 2 channels, or more frames than the bus holds
	 */
	public void add(byte[] pcm, int channels, double from, double to) {
		if (channels < 1 || channels > STEREO) {
			throw new IllegalArgumentException("A bus takes mono or stereo, not " + channels + " channels");
		}
		int frameBytes = channels * Pcm16.SAMPLE_BYTES;
		int frames = pcm.length / frameBytes;
		if (frames > left.length) {
			throw new IllegalArgumentException(frames + " frames, the bus holds " + left.length);
		}
		int rightOffset = (channels - 1) * Pcm16.SAMPLE_BYTES;
		double step = (to - from) / Math.max(1, frames - 1);
		for (int frame = 0; frame < frames; frame++) {
			int at = frame * frameBytes;
			float scale = (float) (from + step * frame) / SAMPLE_SCALE;
			left[frame] += Pcm16.sampleAt(pcm, at) * scale;
			right[frame] += Pcm16.sampleAt(pcm, at + rightOffset) * scale;
		}
		filled = Math.max(filled, frames);
	}

	/**
	 * The frames of the longest block added since the last clear.
	 *
	 * @return the frames
	 */
	public int frames() {
		return filled;
	}

	/**
	 * Writes the channel a speaker plays: one side, or their mean for {@link OutputChannel#BOTH}.
	 *
	 * @param channel the channel
	 * @param out where the {@link #frames()} samples go
	 */
	public void take(OutputChannel channel, float[] out) {
		switch (channel) {
			case LEFT -> System.arraycopy(left, 0, out, 0, filled);
			case RIGHT -> System.arraycopy(right, 0, out, 0, filled);
			case BOTH -> {
				for (int i = 0; i < filled; i++) {
					out[i] = (left[i] + right[i]) / STEREO;
				}
			}
		}
	}
}
