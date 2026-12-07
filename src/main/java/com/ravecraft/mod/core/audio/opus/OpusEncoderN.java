package com.ravecraft.mod.core.audio.opus;

import com.ravecraft.mod.core.audio.StreamFormat;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import io.github.jaredmdobson.concentus.OpusApplication;
import io.github.jaredmdobson.concentus.OpusEncoder;
import io.github.jaredmdobson.concentus.OpusException;
import io.github.jaredmdobson.concentus.OpusSignal;
import java.util.Arrays;

/** Encodes 20 ms interleaved 48 kHz frames of one or two channels into Opus packets of at most {@link StreamFormat#MAX_FRAME_BYTES}. Not thread-safe. */
public final class OpusEncoderN {
	private final OpusEncoder encoder;
	private final int channels;
	private final byte[] out = new byte[StreamFormat.MAX_FRAME_BYTES];

	/**
	 * Creates a 48 kHz encoder tuned for music.
	 *
	 * @param layout the channel layout, which sets the channel count and the bitrate
	 */
	public OpusEncoderN(ChannelLayout layout) {
		channels = layout.channels();
		try {
			encoder = new OpusEncoder(StreamFormat.SAMPLE_RATE, channels, OpusApplication.OPUS_APPLICATION_AUDIO);
		} catch (OpusException e) {
			throw new IllegalStateException("Cannot create Opus encoder", e);
		}
		encoder.setBitrate(layout.bitrate());
		encoder.setComplexity(StreamFormat.COMPLEXITY);
		encoder.setSignalType(OpusSignal.OPUS_SIGNAL_MUSIC);
	}

	/**
	 * Encodes one frame.
	 *
	 * @param interleavedFrame exactly {@link StreamFormat#FRAME_SAMPLES} samples per channel, interleaved
	 * @return the Opus packet
	 */
	public byte[] encode(short[] interleavedFrame) {
		int expected = StreamFormat.FRAME_SAMPLES * channels;
		if (interleavedFrame.length != expected) {
			throw new IllegalArgumentException("Expected " + expected + " samples, got " + interleavedFrame.length);
		}
		try {
			int length = encoder.encode(interleavedFrame, 0, StreamFormat.FRAME_SAMPLES, out, 0, out.length);
			return Arrays.copyOf(out, length);
		} catch (OpusException e) {
			throw new IllegalStateException("Opus encoding failed", e);
		}
	}
}
