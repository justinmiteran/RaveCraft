package com.ravecraft.mod.core.speaker;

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
}
