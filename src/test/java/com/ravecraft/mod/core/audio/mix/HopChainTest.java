package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.ravecraft.mod.core.mixer.VoieSettings;

class HopChainTest {
	private static final int RATE = 48_000;

	private static double rmsDb(VoieSettings voie, double hz) {
		HopChain chain = new HopChain(RATE);
		float[] block = new float[RATE];
		double in = 0;
		double out = 0;
		for (int pass = 0; pass < 2; pass++) {
			for (int i = 0; i < block.length; i++) {
				block[i] = (float) Math.sin(2 * Math.PI * hz * i / RATE);
			}
			float[] dry = block.clone();
			chain.process(block, block.length, voie, 1);
			if (pass == 1) {
				for (int i = 0; i < block.length; i++) {
					in += dry[i] * dry[i];
					out += block[i] * block[i];
				}
			}
		}
		return 10 * Math.log10(out / in);
	}

	@Test
	void flatSettingsPassTheSignal() {
		assertEquals(0, rmsDb(VoieSettings.DEFAULT, 1_000), 0.01);
	}

	@Test
	void lowCutRemovesBass() {
		assertTrue(rmsDb(VoieSettings.DEFAULT.withLowCut(true), 30) < -6);
	}

	@Test
	void gainRampsAcrossOneBlock() {
		HopChain chain = new HopChain(RATE);
		float[] block = new float[256];
		Arrays.fill(block, 0.5f);
		chain.process(block, block.length, VoieSettings.DEFAULT, 1);
		Arrays.fill(block, 0.5f);
		chain.process(block, block.length, VoieSettings.DEFAULT, 0);
		assertEquals(0.5, block[0], 0.01);
		assertEquals(0, block[block.length - 1], 0.01);
		for (int i = 1; i < block.length; i++) {
			assertTrue(block[i] <= block[i - 1] + 1e-6);
		}
	}
}
