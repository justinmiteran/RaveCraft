package com.ravecraft.mod.core.cable.shape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LineBudgetTest {
	@Test
	void cuboidsAndLinesShareTheBudget() {
		LineBudget budget = new LineBudget(26);

		assertTrue(budget.take(LineBudget.CUBOID));
		assertTrue(budget.take(LineBudget.CUBOID));
		assertTrue(budget.take(1));
		assertTrue(budget.take(1));
		assertFalse(budget.take(1));
		assertEquals(0, budget.left());
	}

	@Test
	void aCuboidThatDoesNotFitIsRefusedAndCostsNothing() {
		LineBudget budget = new LineBudget(LineBudget.CUBOID + 5);

		assertTrue(budget.take(LineBudget.CUBOID));
		assertFalse(budget.take(LineBudget.CUBOID));
		assertEquals(5, budget.left());
		assertTrue(budget.take(1));
	}

	@Test
	void frameBudgetBoundsThousandsOfClips() {
		LineBudget budget = new LineBudget(4096);
		int drawn = 0;
		for (int i = 0; i < 4096; i++) {
			if (budget.take(LineBudget.CUBOID)) {
				drawn++;
			}
		}
		assertEquals(4096 / LineBudget.CUBOID, drawn);
	}
}
