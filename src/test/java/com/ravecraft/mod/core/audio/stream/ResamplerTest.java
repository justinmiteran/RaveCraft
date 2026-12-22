package com.ravecraft.mod.core.audio.stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ResamplerTest {
	private static final int EDGE = 2_400;

	private static short[] sine(int rate, double frequency, int samples) {
		short[] out = new short[samples];
		for (int i = 0; i < samples; i++) {
			out[i] = (short) Math.round(10_000 * Math.sin(2 * Math.PI * frequency * i / rate));
		}
		return out;
	}

	private static int zeroCrossings(short[] samples) {
		int count = 0;
		for (int i = 1; i < samples.length; i++) {
			if ((samples[i - 1] < 0) != (samples[i] < 0)) {
				count++;
			}
		}
		return count;
	}

	private static short[] concat(short[] a, short[] b) {
		short[] out = Arrays.copyOf(a, a.length + b.length);
		System.arraycopy(b, 0, out, a.length, b.length);
		return out;
	}

	@Test
	void resamplingKeepsFrequency() {
		short[] input = sine(44_100, 1000, 44_100);
		Resampler resampler = new Resampler(44_100);
		int[] blocks = {1000, 4410, 3, 9000, 12_345, 7, 17_335};
		short[] output = new short[0];
		int at = 0;
		for (int block : blocks) {
			short[] part = Arrays.copyOfRange(input, at, at + block);
			output = concat(output, resampler.process(part, part.length));
			at += block;
		}
		assertEquals(44_100, at);
		output = concat(output, resampler.flush());
		assertEquals(48_000, output.length, 2);
		assertEquals(2_000, zeroCrossings(output), 4);
	}

	@Test
	void sameRateIsIdentity() {
		short[] input = sine(48_000, 440, 1234);
		assertArrayEquals(input, new Resampler(48_000).process(input, input.length));
	}

	@Test
	void theFlushedOutputLastsAsLongAsTheInput() {
		for (int rate : new int[] {8_000, 11_025, 44_100, 44_101, 96_000, 192_000}) {
			assertEquals(48_000, resample(rate, sine(rate, 200, rate)).length, 1, "from " + rate);
		}
	}

	@Test
	void trebleKeepsItsLevelWithoutParasites() {
		for (int rate : new int[] {44_100, 44_101, 96_000}) {
			for (int frequency : new int[] {1_000, 10_000, 15_000, 18_000}) {
				short[] output = resample(rate, sine(rate, frequency, rate));
				double level = level(output, frequency);
				String what = frequency + " Hz from " + rate;
				assertEquals(0, 20 * Math.log10(level / 10_000), 0.2, what);
				double parasites = Math.sqrt(2 * Math.max(0, power(output) - level * level / 2));
				assertTrue(parasites < 10_000 * 0.002, what + ": parasites " + parasites);
			}
		}
	}

	@Test
	void whatIsAboveTheOutputRangeIsRemovedNotFolded() {
		assertTrue(Math.sqrt(2 * power(resample(96_000, sine(96_000, 30_000, 96_000)))) < 10);
	}

	@Test
	void fullScaleOvershootIsClippedNotWrapped() {
		short[] square = new short[44_100];
		for (int i = 0; i < square.length; i++) {
			square[i] = i / 50 % 2 == 0 ? Short.MAX_VALUE : Short.MIN_VALUE;
		}
		short[] output = resample(44_100, square);
		for (int i = 1_000; i < 2_000; i++) {
			int input = i * 441 / 480;
			if (input % 50 > 2 && input % 50 < 47) {
				assertEquals(square[input] > 0, output[i] > 0, "sample " + i);
			}
		}
	}

	private static short[] resample(int rate, short[] input) {
		Resampler resampler = new Resampler(rate);
		return concat(resampler.process(input, input.length), resampler.flush());
	}

	/** The amplitude of {@code frequency} in a second of sound, its edges left out. */
	private static double level(short[] samples, double frequency) {
		double cos = 0;
		double sin = 0;
		for (int i = EDGE; i < samples.length - EDGE; i++) {
			double angle = 2 * Math.PI * frequency * i / 48_000;
			cos += samples[i] * Math.cos(angle);
			sin += samples[i] * Math.sin(angle);
		}
		return 2 * Math.hypot(cos, sin) / (samples.length - 2 * EDGE);
	}

	private static double power(short[] samples) {
		double sum = 0;
		for (int i = EDGE; i < samples.length - EDGE; i++) {
			sum += (double) samples[i] * samples[i];
		}
		return sum / (samples.length - 2 * EDGE);
	}
}
