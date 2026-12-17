package com.ravecraft.mod.core.acoustics;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SoftClipTest {
	@Test
	void belowOneIsUntouched() {
		float[] s = {0.5f, -0.25f};
		SoftClip.process(s, 2, 1.0);
		assertArrayEquals(new float[] {0.5f, -0.25f}, s);
	}

	@Test
	void outputStaysBounded() {
		float[] s = {1f, -1f, 0.9f};
		SoftClip.process(s, 3, 3.0);
		for (float v : s) {
			assertTrue(Math.abs(v) <= 1f + 1e-6);
		}
	}

	@Test
	void moreDriveFlattensMore() {
		assertTrue(crest(1.2, 1) > crest(3.0, 1));
	}

	@Test
	void aSlightOverloadIsHeard() {
		// a clean sine's crest is 1.414; 10 % over the amp's power must already squash it audibly
		assertTrue(crest(1.1, 0.5) < 1.33, "crest " + crest(1.1, 0.5));
	}

	@Test
	void onlyCountSamplesAreTouched() {
		float[] s = {0.8f, 0.8f};
		SoftClip.process(s, 1, 2.0);
		assertEquals(0.8f, s[1]);
	}

	private static double crest(double drive, double amplitude) {
		float[] s = new float[48_000 / 440 * 440];
		for (int i = 0; i < s.length; i++) {
			s[i] = (float) (amplitude * Math.sin(2 * Math.PI * 440 * i / 48_000.0));
		}
		SoftClip.process(s, s.length, drive);
		double peak = 0;
		double sum = 0;
		for (float v : s) {
			peak = Math.max(peak, Math.abs(v));
			sum += v * v;
		}
		return peak / Math.sqrt(sum / s.length);
	}
}
