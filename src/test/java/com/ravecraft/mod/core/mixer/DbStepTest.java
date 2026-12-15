package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class DbStepTest {
	@Test
	void faderRunsFromSilentAtTheBottomToTheTopLevel() {
		assertEquals(0.0, DbStep.fraction(DbStep.OFF));
		assertEquals(1.0, DbStep.fraction(DbStep.MAX));
		assertEquals(DbStep.OFF, DbStep.at(0.0));
		assertEquals(DbStep.MAX, DbStep.at(1.0));
	}

	@Test
	void everyStepReadsBackFromItsPlace() {
		for (int db = DbStep.OFF; db <= DbStep.MAX; db++) {
			assertEquals(db, DbStep.at(DbStep.fraction(db)));
		}
	}

	@Test
	void placesOutsideTheFaderClamp() {
		assertEquals(DbStep.OFF, DbStep.at(-0.5));
		assertEquals(DbStep.MAX, DbStep.at(1.5));
	}
}
