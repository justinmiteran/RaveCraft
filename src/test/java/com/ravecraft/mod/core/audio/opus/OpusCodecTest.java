package com.ravecraft.mod.core.audio.opus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.audio.StreamFormat;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import java.util.Random;
import org.junit.jupiter.api.Test;

class OpusCodecTest {
	static short[] sineFrame(int index, double frequency, int amplitude) {
		short[] frame = new short[StreamFormat.FRAME_SAMPLES];
		for (int i = 0; i < frame.length; i++) {
			long n = (long) index * StreamFormat.FRAME_SAMPLES + i;
			frame[i] = (short) Math.round(amplitude * Math.sin(2 * Math.PI * frequency * n / StreamFormat.SAMPLE_RATE));
		}
		return frame;
	}

	static double rms(short[] samples) {
		double sum = 0;
		for (short s : samples) {
			sum += (double) s * s;
		}
		return Math.sqrt(sum / samples.length);
	}

	static int zeroCrossings(short[] samples, short previous) {
		int count = 0;
		short last = previous;
		for (short s : samples) {
			if ((last < 0 && s >= 0) || (last >= 0 && s < 0)) {
				count++;
			}
			last = s;
		}
		return count;
	}

	@Test
	void encodedFrameFitsCap() {
		OpusEncoderN encoder = new OpusEncoderN(ChannelLayout.MONO);
		Random random = new Random(1);
		for (int f = 0; f < 50; f++) {
			short[] frame = new short[StreamFormat.FRAME_SAMPLES];
			for (int i = 0; i < frame.length; i++) {
				frame[i] = (short) random.nextInt(Short.MIN_VALUE, Short.MAX_VALUE + 1);
			}
			int length = encoder.encode(frame).length;
			assertTrue(length >= 1 && length <= StreamFormat.MAX_FRAME_BYTES, "frame " + f + " is " + length + " bytes");
		}
	}

	@Test
	void roundTripKeepsTone() {
		OpusEncoderN encoder = new OpusEncoderN(ChannelLayout.MONO);
		OpusDecoderN decoder = new OpusDecoderN(1);
		double inputRms = 10_000 / Math.sqrt(2);
		int crossings = 0;
		double rmsSum = 0;
		short previous = 0;
		for (int f = 0; f < 50; f++) {
			short[] decoded = decoder.decode(encoder.encode(sineFrame(f, 1000, 10_000)));
			assertEquals(StreamFormat.FRAME_SAMPLES, decoded.length);
			if (f >= 5) {
				crossings += zeroCrossings(decoded, previous);
				rmsSum += rms(decoded);
			}
			previous = decoded[decoded.length - 1];
		}
		double outputRms = rmsSum / 45;
		assertEquals(inputRms, outputRms, inputRms * 0.3);
		assertEquals(1800, crossings, 1800 * 0.05);
	}

	@Test
	void lostFrameConcealsWithoutThrowing() {
		OpusEncoderN encoder = new OpusEncoderN(ChannelLayout.MONO);
		OpusDecoderN decoder = new OpusDecoderN(1);
		for (int f = 0; f < 10; f++) {
			decoder.decode(encoder.encode(sineFrame(f, 1000, 10_000)));
		}
		assertEquals(StreamFormat.FRAME_SAMPLES, decoder.decode(null).length);
	}

	@Test
	void corruptFrameGivesSilence() {
		short[] decoded = new OpusDecoderN(1).decode(new byte[]{(byte) 0xFF, 1, 2});
		assertEquals(StreamFormat.FRAME_SAMPLES, decoded.length);
	}

	@Test
	void wrongFrameSizeRejected() {
		assertThrows(IllegalArgumentException.class, () -> new OpusEncoderN(ChannelLayout.MONO).encode(new short[100]));
	}

	static short[] stereoFrame(int index, boolean leftOn, boolean rightOn) {
		short[] mono = sineFrame(index, 440, 10_000);
		short[] frame = new short[StreamFormat.FRAME_SAMPLES * 2];
		for (int i = 0; i < mono.length; i++) {
			frame[2 * i] = leftOn ? mono[i] : 0;
			frame[2 * i + 1] = rightOn ? mono[i] : 0;
		}
		return frame;
	}

	static short[] side(short[] interleaved, int offset) {
		short[] out = new short[interleaved.length / 2];
		for (int i = 0; i < out.length; i++) {
			out[i] = interleaved[2 * i + offset];
		}
		return out;
	}

	@Test
	void stereoKeepsSidesApart() {
		OpusEncoderN encoder = new OpusEncoderN(ChannelLayout.STEREO);
		OpusDecoderN decoder = new OpusDecoderN(2);
		double left = 0;
		double right = 0;
		for (int f = 0; f < 25; f++) {
			short[] decoded = decoder.decode(encoder.encode(stereoFrame(f, true, false)));
			assertEquals(StreamFormat.FRAME_SAMPLES * 2, decoded.length);
			if (f >= 5) {
				left += rms(side(decoded, 0));
				right += rms(side(decoded, 1));
			}
		}
		assertTrue(left > 10 * right, "left " + left + " right " + right);
	}

	@Test
	void stereoIdenticalSidesStayEqual() {
		OpusEncoderN encoder = new OpusEncoderN(ChannelLayout.STEREO);
		OpusDecoderN decoder = new OpusDecoderN(2);
		for (int f = 0; f < 25; f++) {
			short[] decoded = decoder.decode(encoder.encode(stereoFrame(f, true, true)));
			for (int i = 0; f >= 5 && i < StreamFormat.FRAME_SAMPLES; i++) {
				assertTrue(Math.abs(decoded[2 * i] - decoded[2 * i + 1]) <= 327, "frame " + f + " sample " + i);
			}
		}
	}

	@Test
	void stereoLostFrameAndCap() {
		OpusEncoderN encoder = new OpusEncoderN(ChannelLayout.STEREO);
		OpusDecoderN decoder = new OpusDecoderN(2);
		Random random = new Random(2);
		for (int f = 0; f < 30; f++) {
			short[] frame = new short[StreamFormat.FRAME_SAMPLES * 2];
			for (int i = 0; i < frame.length; i++) {
				frame[i] = (short) random.nextInt(Short.MIN_VALUE, Short.MAX_VALUE + 1);
			}
			assertTrue(encoder.encode(frame).length <= StreamFormat.MAX_FRAME_BYTES);
		}
		assertEquals(StreamFormat.FRAME_SAMPLES * 2, decoder.decode(null).length);
		assertEquals(2, decoder.channels());
	}

	@Test
	void unsupportedChannelCountRejected() {
		assertThrows(IllegalArgumentException.class, () -> new OpusDecoderN(3));
	}
}
