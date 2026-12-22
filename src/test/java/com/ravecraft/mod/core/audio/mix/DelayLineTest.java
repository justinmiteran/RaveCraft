package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class DelayLineTest {
	private static final int RATE = 48_000;
	private static final int N = 4_800;

	private final DelayLine line = new DelayLine(RATE);

	private float[] play(float[] in, int timeMs, int repeats) {
		float[] out = new float[N];
		line.process(in, out, N, timeMs, repeats);
		return out;
	}

	private static float[] impulse() {
		float[] in = new float[N];
		in[0] = 1;
		return in;
	}

	/** The echoes of an impulse over {@code blocks} blocks. */
	private float[] echoes(int blocks, int timeMs, int repeats) {
		float[] all = new float[blocks * N];
		for (int block = 0; block < blocks; block++) {
			System.arraycopy(play(block == 0 ? impulse() : new float[N], timeMs, repeats), 0, all, block * N, N);
		}
		return all;
	}

	@Test
	void echoesFallByTheRepeats() {
		float[] wanted = new float[4 * N];
		wanted[4_800] = 1;
		wanted[9_600] = 0.5f;
		wanted[14_400] = 0.25f;
		assertArrayEquals(wanted, echoes(4, 100, 50), 1e-6f);
	}

	@Test
	void noRepeatsGiveOneEcho() {
		float[] wanted = new float[4 * N];
		wanted[4_800] = 1;
		assertArrayEquals(wanted, echoes(4, 100, 0), 1e-6f);
	}

	@Test
	void theShortestTimeFitsInsideABlock() {
		float[] heard = echoes(1, 20, 50);
		assertEquals(1, heard[960], 1e-6);
		assertEquals(0.5, heard[1_920], 1e-6);
	}

	@Test
	void theLongestTimeFits() {
		assertEquals(1, echoes(21, 2000, 0)[96_000], 1e-6);
	}

	@Test
	void aNewTimeCrossfades() {
		float last = 0;
		for (int block = 0; block < 12; block++) {
			float[] in = new float[N];
			for (int i = 0; i < N; i++) {
				in[i] = (float) (0.5 * Math.sin(2 * Math.PI * 100 * (block * N + i) / RATE));
			}
			for (float sample : play(in, block < 6 ? 200 : 310, 0)) {
				assertTrue(Math.abs(sample - last) < 0.02, "a click in block " + block);
				last = sample;
			}
		}
	}

	@Test
	void repeatsNeverGrow() {
		Random random = new Random(1);
		for (int block = 0; block < 200; block++) {
			float[] in = new float[N];
			for (int i = 0; i < N; i++) {
				in[i] = random.nextFloat() * 2 - 1;
			}
			assertTrue(Peaks.of(play(in, 20, 90)) < 10.01f);
		}
	}

	@Test
	void clearForgets() {
		play(impulse(), 100, 50);
		line.clear();
		assertArrayEquals(new float[N], play(new float[N], 100, 50));
	}
}
