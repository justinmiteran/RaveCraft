package com.ravecraft.mod.core.speaker;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SpeakerKindTest {
	@ParameterizedTest
	@CsvSource({"TOWER, 0.25", "BOOKSHELF, 0", "HOME_SUB, 0", "RUBBER_TOP, 0", "MOLDED_SUB, 0", "PORTABLE, 0",
			"PARTY, 0", "LINE_ARRAY, 0", "FESTIVAL_SUB, 0"})
	void theTowerSoundsAQuarterBlockHigher(SpeakerKind kind, double lift) {
		assertEquals(lift, kind.centreLift(), 1e-9);
	}
}
