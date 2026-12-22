package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LevelGroupsTest {
	private static LevelGroups bars(int count) {
		return new LevelGroups(count, 418);
	}

	@Test
	void aSmallTableHasOneGroup() {
		assertEquals(1, bars(3).groups());
		assertEquals(3, bars(3).size(0));
		assertEquals(44, bars(3).pitch());
	}

	@Test
	void aFullTableHasFourGroups() {
		LevelGroups full = bars(24);
		assertEquals(4, full.groups());
		assertEquals(18, full.first(3));
		assertEquals(6, full.size(3));
		assertEquals(17, full.pitch());
		assertEquals(5, full.left());
	}

	@Test
	void theLastGroupMayBeSmaller() {
		assertEquals(2, bars(7).groups());
		assertEquals(0, bars(7).of(5));
		assertEquals(1, bars(7).of(6));
		assertEquals(1, bars(7).size(1));
	}

	@Test
	void aGroupThatIsGoneBecomesTheLast() {
		assertEquals(0, bars(6).settle(3));
		assertEquals(0, bars(6).settle(0));
		assertEquals(1, bars(7).settle(3));
	}

	@Test
	void theBarsCloseUp() {
		assertEquals(44, bars(9).pitch());
		assertEquals(23, bars(10).pitch());
		assertEquals(23, bars(18).pitch());
		assertEquals(17, bars(19).pitch());
	}

	@Test
	void aPlaceGivesItsBar() {
		LevelGroups full = bars(24);
		assertEquals(0, full.at(5));
		assertEquals(0, full.at(21.9));
		assertEquals(1, full.at(22));
		assertEquals(23, full.at(412.9));
		assertEquals(-1, full.at(4.9));
		assertEquals(-1, full.at(413));
	}
}
