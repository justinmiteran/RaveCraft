package com.ravecraft.mod.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class CountdownTest {
	@Test
	void givesAKeyBackOnceItsTicksHavePassed() {
		Countdown<String> countdown = new Countdown<>();
		countdown.start("a", 2);
		assertEquals(List.of(), countdown.tick());
		assertEquals(List.of("a"), countdown.tick());
		assertEquals(List.of(), countdown.tick());
	}

	@Test
	void startsAgainWhenTheSameKeyIsStartedOnceMore() {
		Countdown<String> countdown = new Countdown<>();
		countdown.start("a", 2);
		countdown.tick();
		countdown.start("a", 2);
		assertEquals(List.of(), countdown.tick());
		assertEquals(List.of("a"), countdown.tick());
	}

	@Test
	void forgetsEveryKeyWhenCleared() {
		Countdown<String> countdown = new Countdown<>();
		countdown.start("a", 1);
		countdown.clear();
		assertEquals(List.of(), countdown.tick());
	}
}
