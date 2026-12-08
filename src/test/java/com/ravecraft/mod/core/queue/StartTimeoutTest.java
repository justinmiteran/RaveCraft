package com.ravecraft.mod.core.queue;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StartTimeoutTest {
	@Test
	void fromTheStartWaitsTheBase() {
		assertEquals(200, StartTimeout.ticks(0));
	}

	@Test
	void growsOneTickPerTwoAndAHalfSeconds() {
		assertEquals(201, StartTimeout.ticks(2_500));
		assertEquals(224, StartTimeout.ticks(60_000));
	}

	@Test
	void partialStepsDoNotCount() {
		assertEquals(200, StartTimeout.ticks(2_499));
	}
}
