package com.ravecraft.mod.core.acoustics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.Biquad.Shape;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class BiquadTest {
	private static final int RATE = 48_000;
	private static final int BLOCK = 4_800;

	private static Biquad aimed(Shape shape, double hz, double gainDb, double q) {
		Biquad filter = new Biquad(RATE);
		filter.aim(shape, hz, gainDb, q, BLOCK);
		return filter;
	}

	@Test
	void aBellPeaksAtItsFrequency() {
		Biquad bell = aimed(Shape.BELL, 1_000, 9, 2);
		assertEquals(9, bell.responseDb(1_000), 0.1);
		assertEquals(0, bell.responseDb(50), 0.1);
	}

	@Test
	void aShelfIsHalfwayAtItsCorner() {
		Biquad shelf = aimed(Shape.LOW_SHELF, 100, 12, 0.7);
		assertEquals(6, shelf.responseDb(100), 0.1);
		assertEquals(12, shelf.responseDb(20), 0.5);
		assertEquals(0, shelf.responseDb(5_000), 0.1);
		assertEquals(12, aimed(Shape.HIGH_SHELF, 8_000, 12, 0.7).responseDb(20_000), 0.5);
	}

	@ParameterizedTest
	@EnumSource(Shape.class)
	void theSoundFollowsTheResponse(Shape shape) {
		Biquad filter = aimed(shape, 900, 8, 0.7);
		double in = 0;
		double out = 0;
		for (int i = 0; i < 2 * RATE; i++) {
			double x = Math.sin(2 * Math.PI * 1_000 * i / RATE);
			double y = filter.next(x);
			if (i >= RATE) {
				in += x * x;
				out += y * y;
			}
		}
		assertEquals(filter.responseDb(1_000), 10 * Math.log10(out / in), 0.1);
	}

	/** The largest step between two samples in one block of an 83 Hz sine, whose first sample is {@code start}. */
	private static double largestStep(Biquad filter, int start) {
		double largest = 0;
		double before = Double.NaN;
		for (int i = start; i < start + BLOCK; i++) {
			double y = filter.next(0.1 * Math.sin(2 * Math.PI * 83 * i / RATE));
			largest = Double.isNaN(before) ? 0 : Math.max(largest, Math.abs(y - before));
			before = y;
		}
		return largest;
	}

	@Test
	void aFrequencyJumpDoesNotStep() {
		Biquad filter = aimed(Shape.BELL, 100, 15, 0.7);
		for (int block = 0; block < 10; block++) {
			largestStep(filter, block * BLOCK);
		}
		double steady = largestStep(filter, 10 * BLOCK);
		filter.aim(Shape.BELL, 5_000, 15, 0.7, BLOCK);
		double jump = largestStep(filter, 11 * BLOCK);
		double after = largestStep(filter, 12 * BLOCK);
		assertTrue(jump <= 1.5 * Math.max(steady, after), () -> jump + " vs " + steady + " and " + after);
	}

	@Test
	void aFlatBandIsIdleOnceItsTailIsGone() {
		Biquad filter = aimed(Shape.BELL, 1_000, 0, 1);
		assertTrue(filter.idle());
		filter.aim(Shape.BELL, 1_000, 6, 1, BLOCK);
		assertFalse(filter.idle());
		largestStep(filter, 0);
		filter.aim(Shape.BELL, 1_000, 0, 1, BLOCK);
		largestStep(filter, BLOCK);
		largestStep(filter, 2 * BLOCK);
		assertTrue(filter.idle());
	}

	/** A band of 15 dB that changes its shape and its frequency at once, under a unit sine. */
	@ParameterizedTest
	@ValueSource(doubles = {20, 100, 400, 1_000, 2_000, 5_000, 12_000})
	void aNewShapeElsewhereDoesNotBurst(double tone) {
		for (double q : new double[] {0.7, 10}) {
			Biquad filter = aimed(Shape.BELL, 8_000, 15, q);
			double peak = 0;
			for (int i = -BLOCK; i < 3 * BLOCK; i++) {
				if (i == 0) {
					filter.aim(Shape.LOW_SHELF, 20, 15, 0.7, BLOCK);
				}
				peak = Math.max(peak, Math.abs(filter.next(Math.sin(2 * Math.PI * tone * i / RATE))));
			}
			double loudest = 1.2 * Decibels.toAmplitude(15);
			assertTrue(peak <= loudest, peak + " at Q " + q);
		}
	}
}
