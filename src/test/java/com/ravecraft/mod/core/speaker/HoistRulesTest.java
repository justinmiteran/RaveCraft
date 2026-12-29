package com.ravecraft.mod.core.speaker;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.speaker.HoistRules.Column;
import com.ravecraft.mod.core.speaker.HoistRules.Move;
import org.junit.jupiter.api.Test;

class HoistRulesTest {
	private static Move step(int chain, boolean down) {
		return HoistRules.step(new Column(chain, true, true, false), down);
	}

	@Test
	void goesFromTheMotorToTheEndOfTheChain() {
		assertEquals(Move.OK, step(0, true));
		assertEquals(Move.AT_TOP, step(0, false));
		assertEquals(Move.OK, step(15, true));
		assertEquals(Move.CHAIN_OUT, step(16, true));
		assertEquals(Move.OK, step(16, false));
	}

	@Test
	void saysWhyItRefuses() {
		assertEquals(Move.EMPTY, HoistRules.step(new Column(0, false, true, false), true));
		assertEquals(Move.BLOCKED, HoistRules.step(new Column(3, true, false, true), true));
		assertEquals(Move.CLIPPED, HoistRules.step(new Column(3, true, true, true), false));
	}

	@Test
	void givesTheFirstReason() {
		assertEquals(Move.EMPTY, HoistRules.step(new Column(0, false, false, true), false));
		assertEquals(Move.AT_TOP, HoistRules.step(new Column(0, true, false, false), false));
	}
}
