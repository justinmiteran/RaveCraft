package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.mixer.EqBand;
import com.ravecraft.mod.core.mixer.EqCurve;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.Arrays;
import org.junit.jupiter.api.Test;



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
			chain.filter(block, block.length, voie);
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
	void theLowCutFollowsItsFrequency() {
		VoieSettings cut = VoieSettings.DEFAULT.withLowCut(true).withProcessing(VoieProcessing.DEFAULT.withCutHz(400));
		assertEquals(-6, rmsDb(cut, 400), 0.5);
		assertTrue(rmsDb(cut, 200) < -20);
	}

	@Test
	void aBandActsOnTheSound() {
		VoieSettings voie = VoieSettings.DEFAULT
				.withProcessing(VoieProcessing.DEFAULT.withBand(2, EqBand.fresh(2).withGain(9)));
		double heard = rmsDb(voie, 1_000);
		assertTrue(heard > 2, () -> "heard " + heard);
		assertEquals(new EqCurve(voie).db(1_000), heard, 0.1);
	}

	@Test
	void trebleActsWhereMusicHasHighs() {
		double flat = rmsDb(VoieSettings.DEFAULT, 8_000);
		assertTrue(rmsDb(VoieSettings.DEFAULT.withHigh(15), 8_000) - flat > 9, "boost at 8 kHz");
		assertTrue(rmsDb(VoieSettings.DEFAULT.withHigh(-15), 8_000) - flat < -9, "cut at 8 kHz");
		assertEquals(rmsDb(VoieSettings.DEFAULT, 1_000), rmsDb(VoieSettings.DEFAULT.withHigh(15), 1_000), 1, "the mids stay");
	}

	@Test
	void inputGainRampsAcrossOneBlock() {
		HopChain chain = new HopChain(RATE);
		float[] block = new float[256];
		Arrays.fill(block, 0.5f);
		chain.filter(block, block.length, VoieSettings.DEFAULT);
		Arrays.fill(block, 0.5f);
		chain.filter(block, block.length, VoieSettings.DEFAULT.withGain(-VoieSettings.MAX_GAIN));
		assertEquals(0.5, block[0], 0.01);
		assertEquals(0.05, block[block.length - 1], 0.01);
		for (int i = 1; i < block.length; i++) {
			assertTrue(block[i] <= block[i - 1] + 1e-6);
		}
	}

	/**
	 * Runs {@code blocks} blocks of a sine through {@code chain}, the last with {@code last}; the largest step of each block,
	 * counted from the last sample of the block before. */
	private static double[] steps(HopChain chain, double hz, double amplitude, VoieSettings first, VoieSettings last,
			int blocks) {
		int size = 4_800;
		double[] largest = new double[blocks];
		float[] block = new float[size];
		float before = 0;
		for (int b = 0; b < blocks; b++) {
			for (int i = 0; i < size; i++) {
				block[i] = (float) (amplitude * Math.sin(2 * Math.PI * hz * (b * size + i) / RATE));
			}
			chain.filter(block, size, b == blocks - 1 ? last : first);
			largest[b] = b == 0 ? 0 : Math.abs(block[0] - before);
			for (int i = 1; i < size; i++) {
				largest[b] = Math.max(largest[b], Math.abs(block[i] - block[i - 1]));
			}
			before = block[size - 1];
		}
		return largest;
	}

	@Test
	void switchingTheLowCutOnDoesNotJump() {
		double[] largest = steps(new HopChain(RATE), 43, 1, VoieSettings.DEFAULT, VoieSettings.DEFAULT.withLowCut(true),
				10);
		assertTrue(largest[9] <= largest[8] * 1.5, () -> Arrays.toString(largest));
	}

	@Test
	void anEqJumpDoesNotStep() {
		VoieSettings boosted = VoieSettings.DEFAULT.withLow(VoieSettings.MAX_EQ);
		double[] steady = steps(new HopChain(RATE), 83, 0.1, boosted, boosted, 10);
		double[] jump = steps(new HopChain(RATE), 83, 0.1, VoieSettings.DEFAULT, boosted, 10);
		assertTrue(jump[9] <= steady[9] * 4, () -> jump[9] + " vs " + steady[9]);
	}
}
