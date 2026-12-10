package com.ravecraft.mod.core.controls;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class WheelTest {
	@Test
	void aNotchIsOneStepUpOrDown() {
		assertEquals(1, Wheel.step(1.0));
		assertEquals(-1, Wheel.step(-3.0));
		assertEquals(0, Wheel.step(0.0));
	}

	@Test
	void seekingMovesFiveSecondsAndStaysInTheTrack() {
		assertEquals(OptionalLong.of(15_000), Wheel.seek(10_000, 60_000, 1.0));
		assertEquals(OptionalLong.of(0), Wheel.seek(2_000, 60_000, -1.0));
		assertEquals(OptionalLong.of(59_999), Wheel.seek(58_000, 60_000, 1.0));
	}

	@Test
	void noNotchOrUnknownLengthSeeksNothing() {
		assertEquals(OptionalLong.empty(), Wheel.seek(10_000, 60_000, 0.0));
		assertEquals(OptionalLong.empty(), Wheel.seek(10_000, -1, 1.0));
	}
}
