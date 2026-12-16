package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.mixer.Limiter;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class PeakLimiterTest {
	private static final int RATE = 48_000;
	private static final int N = 4_800;
	private static final Limiter ON = new Limiter(true, -20, 150);

	private final PeakLimiter limiter = new PeakLimiter(RATE);
	private final float[] gains = new float[N];

	private void run(double peak, Limiter with, double unit) {
		float[] peaks = new float[N];
		Arrays.fill(peaks, (float) peak);
		limiter.gains(peaks, N, with, unit, gains);
	}

	@Test
	void nothingPassesTheThreshold() {
		float[] peaks = new float[N];
		for (int block = 0; block < 5; block++) {
			for (int i = 0; i < N; i++) {
				peaks[i] = (float) Math.abs(0.5 * Math.sin(2 * Math.PI * 100 * (block * N + i) / RATE));
			}
			limiter.gains(peaks, N, ON, 1, gains);
			for (int i = 0; block > 0 && i < N; i++) {
				assertTrue(peaks[i] * gains[i] <= 0.1 + 1e-4, "sample " + i + " of block " + block);
			}
		}
	}

	@Test
	void theReleaseTakesItsTime() {
		run(0.5, ON, 1);
		run(0.5, ON, 1);
		assertEquals(13.98, limiter.reductionDb(), 0.01);
		run(0.05, ON, 1);
		run(0.05, ON, 1);
		double after150 = -20 * Math.log10(gains[N / 2 - 1]);
		assertEquals(0.37 * 13.98, after150, 0.03 * 13.98);
	}

	@Test
	void theUnitCountsInTheLevel() {
		run(1, ON, 0.05);
		run(1, ON, 0.05);
		assertEquals(1, gains[N - 1]);
		assertEquals(0, limiter.reductionDb());
	}

	@Test
	void aNewSettingGlides() {
		run(0.5, ON.withOn(false), 1);
		float last = gains[N - 1];
		for (Limiter with : new Limiter[] {ON, ON, ON.withThreshold(-40), ON.withThreshold(-40), ON.withOn(false)}) {
			run(0.5, with, 1);
			for (float gain : gains) {
				assertTrue(Math.abs(gain - last) * 0.5 < 0.001, "no step");
				last = gain;
			}
		}
	}

	@Test
	void offIsIdle() {
		assertTrue(limiter.idle(Limiter.DEFAULT));
		assertFalse(limiter.idle(ON));
		run(0.5, ON, 1);
		assertFalse(limiter.idle(Limiter.DEFAULT), "it lets go first");
		for (int block = 0; block < 20; block++) {
			run(0.5, Limiter.DEFAULT, 1);
		}
		assertTrue(limiter.idle(Limiter.DEFAULT));
		assertEquals(1, gains[N - 1], 1e-3);
	}

	@Test
	void silenceIsSafe() {
		run(0, ON, 1);
		assertEquals(1, gains[N - 1]);
	}
}
