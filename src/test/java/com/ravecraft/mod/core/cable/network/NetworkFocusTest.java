package com.ravecraft.mod.core.cable.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class NetworkFocusTest {
	@Test
	void withNoFocusEverythingIsLit() {
		assertTrue(NetworkFocus.lit(null, ChainPlace.NONE));
		assertTrue(NetworkFocus.lit(null, new ChainPlace(2, 3)));
	}

	@Test
	void aFocusLightsTheWayFromThePlayerOnly() {
		ChainPlace focus = new ChainPlace(1, 2);
		assertTrue(NetworkFocus.lit(focus, new ChainPlace(1, 1)));
		assertTrue(NetworkFocus.lit(focus, new ChainPlace(1, 2)));
		assertFalse(NetworkFocus.lit(focus, new ChainPlace(1, 3)));
		assertFalse(NetworkFocus.lit(focus, new ChainPlace(2, 1)));
		assertFalse(NetworkFocus.lit(focus, ChainPlace.NONE));
	}

	@Test
	void theTagNamesTheOutputAndTheStep() {
		assertEquals(Optional.of(new NetworkFocus.Tag(0, 2)), NetworkFocus.tag(new ChainPlace(1, 2)));
		assertEquals(Optional.of(new NetworkFocus.Tag(1, 1)), NetworkFocus.tag(new ChainPlace(2, 1)));
		assertTrue(NetworkFocus.tag(ChainPlace.NONE).isEmpty());
	}
}
