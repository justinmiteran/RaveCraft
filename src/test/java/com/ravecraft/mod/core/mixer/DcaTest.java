package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class DcaTest {
	@Test
	void noGroupChangesNothing() {
		assertEquals(1, Dca.amplitude(0, List.of(DbStep.OFF, DbStep.OFF, DbStep.OFF, DbStep.OFF)));
	}

	@Test
	void levelsAddUp() {
		assertEquals(DbStep.amplitude(-10), Dca.amplitude(0b101, List.of(-6, 3, -4, DbStep.OFF)), 1e-9);
	}

	@Test
	void oneOffSilences() {
		assertEquals(0, Dca.amplitude(0b11, List.of(6, DbStep.OFF, 0, 0)));
	}
}
