package com.ravecraft.mod.core.speaker;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ColumnRulesTest {
	@Test
	void hangsOnePlaceBelowWhatIsAbove() {
		assertEquals(new ColumnRules.At(1), ColumnRules.spot(0, -1));
		assertEquals(new ColumnRules.At(8), ColumnRules.spot(7, -1));
		assertEquals(ColumnRules.Refusal.FULL, ColumnRules.spot(8, -1));
	}

	@Test
	void standsOnTheGroundWithNothingAbove() {
		assertEquals(new ColumnRules.At(ColumnRules.GROUND), ColumnRules.spot(-1, 0));
		assertEquals(new ColumnRules.At(ColumnRules.GROUND), ColumnRules.spot(-1, 7));
		assertEquals(ColumnRules.Refusal.FULL, ColumnRules.spot(-1, 8));
		assertEquals(ColumnRules.Refusal.NO_SUPPORT, ColumnRules.spot(-1, -1));
	}

	@Test
	void hangingWinsOverStanding() {
		assertEquals(new ColumnRules.At(4), ColumnRules.spot(3, 0));
		assertEquals(new ColumnRules.At(ColumnRules.GROUND), ColumnRules.spot(8, 0));
	}
}
