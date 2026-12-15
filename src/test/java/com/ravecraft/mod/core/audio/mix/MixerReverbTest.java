package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.mixer.ReverbType;
import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

class MixerReverbTest {
	private static final int RATE = 48_000;

	private static float[] run(float[] in, ReverbType type, boolean right) {
		float[] out = new float[in.length];
		new MixerReverb(RATE, right).process(in, out, in.length, type);
		return out;
	}

	private static float[] impulse(double seconds) {
		float[] in = new float[(int) (RATE * seconds)];
		in[0] = 1;
		return in;
	}

	private static double rms(float[] s, double from, double to) {
		double sum = 0;
		int a = (int) (from * RATE);
		int b = (int) (to * RATE);
		for (int i = a; i < b; i++) {
			sum += s[i] * s[i];
		}
		return Math.sqrt(sum / (b - a));
	}

	private static double peak(float[] s, int from) {
		double max = 0;
		for (int i = from; i < s.length; i++) {
			max = Math.max(max, Math.abs(s[i]));
		}
		return max;
	}

	private static float[] noise(long seed, int count) {
		Random random = new Random(seed);
		float[] s = new float[count];
		for (int i = 0; i < count; i++) {
			s[i] = random.nextFloat() * 2 - 1;
		}
		return s;
	}

	@Test
	void silenceInSilenceOut() {
		assertEquals(0, peak(run(new float[RATE], ReverbType.HALL, false), 0));
	}

	/** A tail must reach true silence, not linger in subnormal floats, which the CPU computes very slowly. */
	@Test
	void aTailFadesToExactZero() {
		float[] out = run(impulse(10), ReverbType.HALL, false);
		for (int i = out.length - RATE; i < out.length; i++) {
			assertEquals(0f, out[i], "sample " + i);
		}
	}

	@Test
	void anImpulseRingsThenDies() {
		float[] out = run(impulse(7), ReverbType.HALL, false);
		assertTrue(rms(out, 0.05, 0.1) > 1e-4, "rings");
		assertTrue(peak(out, 6 * RATE) < 1e-4, "dies");
	}

	@Test
	void aHallRingsLongerThanARoom() {
		assertTrue(rms(run(impulse(2), ReverbType.HALL, false), 0.5, 1.5)
				> rms(run(impulse(2), ReverbType.ROOM, false), 0.5, 1.5));
	}

	@Test
	void itIsLinear() {
		float[] a = noise(1, RATE / 2);
		float[] b = noise(2, RATE / 2);
		float[] sum = new float[a.length];
		for (int i = 0; i < a.length; i++) {
			sum[i] = a[i] + b[i];
		}
		float[] outA = run(a, ReverbType.PLATE, false);
		float[] outB = run(b, ReverbType.PLATE, false);
		float[] expected = new float[a.length];
		for (int i = 0; i < a.length; i++) {
			expected[i] = outA[i] + outB[i];
		}
		assertArrayEquals(expected, run(sum, ReverbType.PLATE, false), 1e-5f);
	}

	@Test
	void bothSidesDiffer() {
		assertFalse(Arrays.equals(run(impulse(1), ReverbType.ROOM, false), run(impulse(1), ReverbType.ROOM, true)));
	}

	@Test
	void fullScaleNoiseStaysUnderFullScale() {
		assertTrue(peak(run(noise(3, 2 * RATE), ReverbType.HALL, false), 0) < 1.0);
	}
}
