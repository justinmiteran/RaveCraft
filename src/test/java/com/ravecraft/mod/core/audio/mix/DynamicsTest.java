package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.Decibels;
import com.ravecraft.mod.core.mixer.Compressor;
import com.ravecraft.mod.core.mixer.Gate;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class DynamicsTest {
	private static final int RATE = 48_000;
	private static final double CLOSE_DB = 0.1;
	private static final VoieProcessing COMPRESSED = VoieProcessing.DEFAULT.withComp(Compressor.DEFAULT.withOn(true));
	private static final VoieProcessing GATED = VoieProcessing.DEFAULT.withGate(Gate.DEFAULT.withOn(true));

	private final Dynamics dynamics = new Dynamics(RATE);

	/** The gains, in decibels, of some milliseconds of a steady level. */
	private double[] hold(double levelDb, int ms, VoieProcessing with, double unit) {
		float[] peaks = new float[RATE / 1000 * ms];
		Arrays.fill(peaks, (float) Decibels.toAmplitude(levelDb));
		float[] gains = new float[peaks.length];
		dynamics.gains(peaks, peaks.length, with, unit, gains);
		double[] db = new double[gains.length];
		Arrays.setAll(db, i -> Decibels.fromAmplitude(gains[i]));
		return db;
	}

	private double settled(double levelDb, VoieProcessing with) {
		hold(levelDb, 2_000, with, 1);
		return hold(levelDb, 1, with, 1)[0];
	}

	@Test
	void theCompressorSettlesOnItsRatio() {
		assertEquals(-15, settled(0, COMPRESSED), CLOSE_DB);
		assertEquals(15, dynamics.reductionDb(), CLOSE_DB);
	}

	@Test
	void makeupAddsToTheGain() {
		VoieProcessing raised = COMPRESSED.withComp(COMPRESSED.comp().withMakeup(6));
		assertEquals(-9, settled(0, raised), CLOSE_DB);
		assertEquals(15, dynamics.reductionDb(), CLOSE_DB);
	}

	@Test
	void attackAndReleaseTakeTheirTime() {
		hold(-40, 100, COMPRESSED, 1);
		double[] attack = hold(0, 1_000, COMPRESSED, 1);
		assertEquals(-15 * 0.63, attack[RATE / 100], 15 * 0.03);
		double[] release = hold(-200, 600, COMPRESSED, 1);
		assertEquals(0.37, release[RATE / 4] / release[RATE / 10], 0.03);
	}

	@Test
	void theGateClosesUnderItsThreshold() {
		assertEquals(-40, settled(-50, GATED), CLOSE_DB);
		assertFalse(dynamics.open());
		assertEquals(0, settled(-30, GATED), CLOSE_DB);
		assertTrue(dynamics.open());
	}

	@Test
	void theGateDoesNotChatter() {
		settled(-30, GATED);
		assertEquals(0, settled(-41.5, GATED), CLOSE_DB);
		assertTrue(dynamics.open());
	}

	@Test
	void theUnitCountsInTheLevel() {
		hold(0, 2_000, COMPRESSED.withComp(COMPRESSED.comp().withThreshold(-30)), 0.1);
		assertEquals(7.5, dynamics.reductionDb(), CLOSE_DB);
	}

	@Test
	void silenceIsSafe() {
		VoieProcessing both = COMPRESSED.withGate(GATED.gate());
		for (double db : hold(Double.NEGATIVE_INFINITY, 1_000, both, 1)) {
			assertTrue(Double.isFinite(db));
		}
		assertFalse(dynamics.open());
		assertEquals(0, dynamics.reductionDb(), 1e-9);
		assertEquals(-15, settled(0, both), CLOSE_DB);
	}

	@Test
	void turningOffFadesBack() {
		VoieProcessing both = COMPRESSED.withGate(GATED.gate()).withComp(COMPRESSED.comp().withMakeup(6));
		for (double levelDb : new double[] {0, -60}) {
			double before = settled(levelDb, both);
			for (double db : hold(levelDb, 3_000, VoieProcessing.DEFAULT, 1)) {
				assertEquals(Decibels.toAmplitude(before), Decibels.toAmplitude(db), 0.02);
				before = db;
			}
			assertTrue(dynamics.idle(VoieProcessing.DEFAULT));
			assertFalse(dynamics.idle(both));
		}
	}
}
