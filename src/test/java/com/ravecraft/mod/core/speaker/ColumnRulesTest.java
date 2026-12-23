package com.ravecraft.mod.core.speaker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ColumnRulesTest {
	@Test
	void sixteenIsTheMost() {
		assertTrue(ColumnRules.fits(15));
		assertFalse(ColumnRules.fits(16));
	}

	@Test
	void onlyBumperOrModuleHolds() {
		assertTrue(ColumnRules.mayHang(ColumnRules.Hang.BUMPER));
		assertTrue(ColumnRules.mayHang(ColumnRules.Hang.MODULE));
		assertFalse(ColumnRules.mayHang(ColumnRules.Hang.NONE));
	}

	@Test
	void aColumnWithoutAnchorIsCut() {
		assertTrue(new ColumnRules.Column(3, 0, false).cut());
		assertFalse(new ColumnRules.Column(3, 0, true).cut());
	}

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
	}
}
