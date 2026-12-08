package com.ravecraft.mod.core.audio.opus;

import com.ravecraft.mod.core.audio.StreamFormat;
import io.github.jaredmdobson.concentus.OpusDecoder;
import io.github.jaredmdobson.concentus.OpusException;
import org.jspecify.annotations.Nullable;

/** Decodes Opus frames back to 20 ms of interleaved 48 kHz audio, concealing lost frames. Not thread-safe. */
public final class OpusDecoderN {
	private final OpusDecoder decoder;
	private final int channels;

	/**
	 * Creates a 48 kHz decoder.
	 *
	 * @param channels 1 or 2
	 */
	public OpusDecoderN(int channels) {
		if (channels < 1 || channels > 2) {
			throw new IllegalArgumentException("Unsupported channel count " + channels);
		}
		this.channels = channels;
		try {
			decoder = new OpusDecoder(StreamFormat.SAMPLE_RATE, channels);
		} catch (OpusException e) {
			throw new IllegalStateException("Cannot create Opus decoder", e);
		}
	}

	/**
	 * Returns the channel count.
	 *
	 * @return 1 or 2
	 */
	public int channels() {
		return channels;
	}

	/**
	 * Decodes {@code frame}, or conceals a lost frame when it is null. Corrupt data gives silence.
	 *
	 * @param frame the Opus frame, or null when lost
	 * @return the decoded interleaved samples, {@code FRAME_SAMPLES * channels} of them
	 */
	public short[] decode(byte @Nullable [] frame) {
		short[] pcm = new short[StreamFormat.FRAME_SAMPLES * channels];
		try {
			if (frame == null) {
				decoder.decode(null, 0, 0, pcm, 0, StreamFormat.FRAME_SAMPLES, false);
			} else {
				decoder.decode(frame, 0, frame.length, pcm, 0, StreamFormat.FRAME_SAMPLES, false);
			}
		} catch (OpusException | RuntimeException e) {
			return new short[pcm.length];
		}
		return pcm;
	}
}
