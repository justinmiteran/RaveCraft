package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class TapTempoTest {
	private final TapTempo tempo = new TapTempo();
	private long now = 5_000;

	private OptionalInt after(int gap) {
		now += gap;
		return tempo.tap(now);
	}

	@Test
	void onePressSetsNothing() {
		assertEquals(OptionalInt.empty(), after(0));
	}

	@Test
	void theMeanOfTheLastFourGaps() {
		after(0);
		assertEquals(OptionalInt.of(1000), after(1000));
		assertEquals(OptionalInt.of(750), after(500));
		after(500);
		after(500);
		assertEquals(OptionalInt.of(500), after(500));
	}

	@Test
	void aLongPauseStartsAgain() {
		after(0);
		after(600);
		assertEquals(OptionalInt.empty(), after(2001));
		assertEquals(OptionalInt.of(300), after(300));
	}

	@Test
	void aFastDoubleClickIsClamped() {
		after(0);
		assertEquals(OptionalInt.of(EffectSettings.MIN_TIME), after(5));
	}
}
