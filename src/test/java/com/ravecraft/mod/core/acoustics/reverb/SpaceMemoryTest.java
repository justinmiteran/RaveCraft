package com.ravecraft.mod.core.acoustics.reverb;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SpaceMemoryTest {
	private static final double THRESHOLD = 10;

	@Test
	void firstTickUsesThreshold() {
		SpaceMemory<String> memory = new SpaceMemory<>();
		assertTrue(memory.same("a", true, 9.5, THRESHOLD));
		assertFalse(memory.same("b", true, 10.5, THRESHOLD));
	}

	@Test
	void hysteresisKeepsPreviousSide() {
		SpaceMemory<String> memory = new SpaceMemory<>();
		memory.same("a", true, 5, THRESHOLD);
		memory.same("b", true, 15, THRESHOLD);
		memory.endTick();
		assertTrue(memory.same("a", true, 10.5, THRESHOLD));
		assertFalse(memory.same("b", true, 9.5, THRESHOLD));
	}

	@Test
	void endTickForgetsAbsentKeys() {
		SpaceMemory<String> memory = new SpaceMemory<>();
		memory.same("a", true, 5, THRESHOLD);
		memory.endTick();
		memory.endTick();
		assertFalse(memory.same("a", true, 10.5, THRESHOLD));
	}
}
