package com.ravecraft.mod.core.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class NetworkFocusTest {
	@Test
	void withNoFocusEverythingIsLit() {
		assertTrue(NetworkFocus.lit(Optional.empty(), ChainPlace.NONE));
		assertTrue(NetworkFocus.lit(Optional.empty(), new ChainPlace(2, 3)));
	}

	@Test
	void aFocusLightsTheWayFromThePlayerOnly() {
		Optional<ChainPlace> focus = Optional.of(new ChainPlace(1, 2));
		assertTrue(NetworkFocus.lit(focus, new ChainPlace(1, 1)));
		assertTrue(NetworkFocus.lit(focus, new ChainPlace(1, 2)));
		assertFalse(NetworkFocus.lit(focus, new ChainPlace(1, 3)));
		assertFalse(NetworkFocus.lit(focus, new ChainPlace(2, 1)));
		assertFalse(NetworkFocus.lit(focus, ChainPlace.NONE));
	}

	@Test
	void theTagNamesTheOutputAndTheStep() {
		assertEquals("1·2", NetworkFocus.tag(new ChainPlace(1, 2)));
		assertEquals("", NetworkFocus.tag(ChainPlace.NONE));
	}
}
