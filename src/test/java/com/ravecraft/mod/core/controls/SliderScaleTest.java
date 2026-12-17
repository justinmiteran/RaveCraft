package com.ravecraft.mod.core.controls;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SliderScaleTest {
	private static final SliderScale GAIN = SliderScale.steps(-61, 0);

	@Test
	void theLowestValueSitsAtTheStartAndTheHighestAtTheEnd() {
		assertEquals(0.0, GAIN.fraction(-61));
		assertEquals(1.0, GAIN.fraction(0));
		assertEquals(-61, GAIN.at(0.0));
		assertEquals(0, GAIN.at(1.0));
	}

	@Test
	void aPlaceSnapsToTheNearestValueAndStaysInRange() {
		for (int value = GAIN.min(); value <= GAIN.max(); value++) {
			assertEquals(value, GAIN.at(GAIN.fraction(value) + 0.005));
		}
		assertEquals(-61, GAIN.at(-0.5));
		assertEquals(0, GAIN.at(1.5));
	}

	@Test
	void aNotchMovesByItsStepsAndStopsAtTheEnds() {
		SliderScale volume = new SliderScale(0, 100, 5);
		assertEquals(55, volume.move(50, 1));
		assertEquals(45, volume.move(50, -1));
		assertEquals(100, volume.move(98, 1));
		assertEquals(0, volume.move(3, -1));
	}

	@Test
	void aTrackSeeksFiveSecondsPerNotchAndStaysInTheTrack() {
		SliderScale track = SliderScale.track(60_000);
		assertEquals(15_000, track.move(10_000, 1));
		assertEquals(0, track.move(2_000, -1));
		assertEquals(59_999, track.move(58_000, 1));
	}

	@Test
	void aTrackOfUnknownLengthStaysAtItsStart() {
		SliderScale track = SliderScale.track(-1);
		assertEquals(0, track.move(0, 1));
		assertEquals(0, track.at(0.7));
		assertEquals(0.0, track.fraction(0));
	}
}
