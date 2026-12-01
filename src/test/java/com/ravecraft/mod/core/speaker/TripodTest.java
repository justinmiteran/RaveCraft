package com.ravecraft.mod.core.speaker;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TripodTest {
	@ParameterizedTest
	@CsvSource({"1, NONE, true, true, OK", "2, ONE_TOP, true, true, OK", "3, NONE, true, true, AT_TOP",
			"1, NONE, false, true, BLOCKED", "1, ONE_TOP, false, true, BLOCKED", "1, OTHER, true, true, NOT_ONE_TOP",
			"1, ONE_TOP, true, false, CABLE_TOO_SHORT"})
	void raising(int height, Tripod.Load load, boolean free, boolean reach, Tripod.Move expected) {
		assertEquals(expected, Tripod.raise(height, load, free, reach));
	}

	@ParameterizedTest
	@CsvSource({"2, NONE, true, OK", "3, ONE_TOP, true, OK", "1, NONE, true, AT_BOTTOM", "2, OTHER, true, NOT_ONE_TOP",
			"2, ONE_TOP, false, CABLE_TOO_SHORT"})
	void lowering(int height, Tripod.Load load, boolean reach, Tripod.Move expected) {
		assertEquals(expected, Tripod.lower(height, load, reach));
	}
}
