package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class DbStepTest {
	@Test
	void theScaleRunsFromSilentToTheTopLevelOneStepPerDecibel() {
		assertEquals(0.0, DbStep.SCALE.fraction(DbStep.OFF));
		assertEquals(1.0, DbStep.SCALE.fraction(DbStep.MAX));
		assertEquals(DbStep.MIN, DbStep.SCALE.move(DbStep.OFF, 1));
		assertEquals(1, DbStep.SCALE.move(0, 1));
	}
}
