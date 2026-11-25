package com.ravecraft.mod.core.acoustics;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EqualizerTest {
	private static final int RATE = 48_000;

	private static float[] sine(double hz, double amplitude, int samples) {
		float[] out = new float[samples];
		for (int i = 0; i < samples; i++) {
			out[i] = (float) (amplitude * Math.sin(2 * Math.PI * hz * i / RATE));
		}
		return out;
	}

	/** RMS level of the second half, in dB. */
	private static double levelDb(float[] samples) {
		double sum = 0;
		int from = samples.length / 2;
		for (int i = from; i < samples.length; i++) {
			sum += samples[i] * samples[i];
		}
		return 10 * Math.log10(sum / (samples.length - from));
	}

	/** An equalizer with only a bass shelf at 150 Hz. */
	private static Equalizer shelf(double db) {
		return new Equalizer(RATE, new DeviceProfile(20, 85, db, 150));
	}

	private static double changeDb(Equalizer eq, double hz) {
		float[] in = sine(hz, 0.5, RATE);
		float[] out = in.clone();
		eq.process(out, out.length);
		return levelDb(out) - levelDb(in);
	}

	@Test
	void bassCutAt60Hz() {
		double change = changeDb(shelf(-6), 60);
		assertTrue(change >= -6.5 && change <= -4.5, "change " + change);
	}

	@Test
	void midUntouchedAt1kHz() {
		double change = changeDb(shelf(-6), 1000);
		assertTrue(Math.abs(change) <= 0.5, "change " + change);
	}

	@Test
	void zeroGainIsIdentity() {
		float[] in = sine(60, 0.5, 4800);
		float[] out = in.clone();
		shelf(0).process(out, out.length);
		assertArrayEquals(in, out, 1e-6f);
	}

	@Test
	void stateCarriesAcrossBlocks() {
		float[] whole = sine(80, 0.5, 4800);
		float[] blocks = whole.clone();
		shelf(-6).process(whole, whole.length);
		Equalizer eq = shelf(-6);
		float[] block = new float[100];
		for (int b = 0; b < 48; b++) {
			System.arraycopy(blocks, b * 100, block, 0, 100);
			eq.process(block, 100);
			System.arraycopy(block, 0, blocks, b * 100, 100);
		}
		assertArrayEquals(whole, blocks, 1e-6f);
	}

	@Test
	void outputClamped() {
		float[] square = new float[4800];
		for (int i = 0; i < square.length; i++) {
			square[i] = (i / 160) % 2 == 0 ? 1f : -1f;
		}
		shelf(6).process(square, square.length);
		for (float s : square) {
			assertTrue(s >= -1f && s <= 1f, "sample " + s);
		}
	}

	@ParameterizedTest
	@CsvSource({"70, -6.0", "35, -24.6", "140, -0.5"})
	void lowCutFallsTwentyFourDecibelsPerOctave(double hz, double expected) {
		assertEquals(expected, changeDb(new Equalizer(RATE, new DeviceProfile(150, 90, 0, 80, 70, 0)), hz), 0.6);
	}

	@ParameterizedTest
	@CsvSource({"120, -6.0", "240, -24.6", "60, -0.5"})
	void highCutFallsTwentyFourDecibelsPerOctave(double hz, double expected) {
		assertEquals(expected, changeDb(new Equalizer(RATE, new DeviceProfile(300, 88, 0, 80, 0, 120)), hz), 0.6);
	}

	@Test
	void noCutLeavesTheSignalIntact() {
		float[] in = sine(60, 0.5, 4800);
		float[] out = in.clone();
		new Equalizer(RATE, new DeviceProfile(1, 90, 0, 80, 0, 0)).process(out, out.length);
		assertArrayEquals(in, out, 1e-6f);
	}
}
