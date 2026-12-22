package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TableStripTest {
	private static TableStrip aux(int index) {
		return new TableStrip(TableStrip.Kind.AUX, index);
	}

	private static TableStrip voie(int index) {
		return new TableStrip(TableStrip.Kind.VOIE, index);
	}

	@Test
	void theAuxComeBeforeTheMatrices() {
		assertEquals(aux(2), TableStrip.bus(2, 3));
		assertEquals(new TableStrip(TableStrip.Kind.MATRIX, 0), TableStrip.bus(3, 3));
	}

	@Test
	void aStripKnowsItsPlace() {
		for (int place = 0; place < 6; place++) {
			assertEquals(place, TableStrip.bus(place, 3).place(3));
		}
		assertEquals(4, voie(4).place(3));
	}

	@Test
	void aStripFollowsItsBlock() {
		assertEquals(voie(7), voie(3).follow(3, 2, 8), "its block is now the fourth one, of two voies each");
		assertEquals(voie(4), voie(3).follow(2, 2, 5), "the last voie became the Master section");
		assertEquals(voie(3), voie(3).follow(-1, 2, 8), "its block is gone");
		assertEquals(voie(1), voie(3).follow(-1, 2, 2));
	}

	@Test
	void anEffectFollowsItsBlock() {
		TableStrip effect = new TableStrip(TableStrip.Kind.EFFECT, 3);
		assertEquals(5, effect.follow(2, 2, 6).index(), "a block came on the left");
		assertEquals(1, effect.follow(-1, 2, 2).index(), "its block is gone");
		assertEquals(3, effect.place(3));
	}

	@Test
	void aDcaStaysWhenTheTableChanges() {
		TableStrip dca = new TableStrip(TableStrip.Kind.DCA, 2);
		for (int block = -1; block < 8; block++) {
			assertEquals(dca, dca.follow(block, 4, 4), "the Master is now the block " + block);
		}
		assertEquals(2, dca.place(3));
	}
}
