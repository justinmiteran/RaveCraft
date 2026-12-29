package com.ravecraft.mod.core.cable.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class NetworkSummaryTextTest {
	private static NetworkSummaryText.Part part(String key, int count) {
		return new NetworkSummaryText.Part(key, OptionalInt.of(count));
	}

	@Test
	void splittersAreCounted() {
		assertTrue(NetworkSummaryText.parts(new NetworkSnapshot.Summary(true, 1, 0, 0, 2, 0, 0, 9, false))
				.contains(part("hud.ravecraft.network.splitters.many", 2)));
	}

	private static NetworkSummaryText.Part part(String key) {
		return new NetworkSummaryText.Part(key, OptionalInt.empty());
	}

	@Test
	void playerSystemWithLooseEnd() {
		assertEquals(List.of(part("hud.ravecraft.network.player"), part("hud.ravecraft.network.speakers.many", 3),
				part("hud.ravecraft.network.loose.one", 1), part("hud.ravecraft.network.length", 42)),
				NetworkSummaryText.parts(new NetworkSnapshot.Summary(true, 3, 0, 0, 0, 0, 1, 42, false)));
	}

	@Test
	void noLooseEndIsOmittedAndPartialIsMarked() {
		assertEquals(List.of(part("hud.ravecraft.network.no_player"), part("hud.ravecraft.network.speakers.one", 1),
				part("hud.ravecraft.network.length", 18), part("hud.ravecraft.network.partial")),
				NetworkSummaryText.parts(new NetworkSnapshot.Summary(false, 1, 0, 0, 0, 0, 0, 18, true)));
	}

	@Test
	void ampsAndMutedSpeakersAreCounted() {
		assertEquals(List.of(part("hud.ravecraft.network.player"), part("hud.ravecraft.network.speakers.many", 2),
				part("hud.ravecraft.network.amps.one", 1), part("hud.ravecraft.network.muted.one", 1),
				part("hud.ravecraft.network.length", 9)),
				NetworkSummaryText.parts(new NetworkSnapshot.Summary(true, 2, 1, 0, 0, 1, 0, 9, false)));
	}

	@Test
	void processorsAreCountedAfterAmps() {
		assertEquals(List.of(part("hud.ravecraft.network.player"), part("hud.ravecraft.network.speakers.one", 1),
				part("hud.ravecraft.network.amps.one", 1), part("hud.ravecraft.network.processors.many", 2),
				part("hud.ravecraft.network.length", 9)),
				NetworkSummaryText.parts(new NetworkSnapshot.Summary(true, 1, 1, 2, 0, 0, 0, 9, false)));
	}

	@Test
	void severalLooseEndsAndNoSpeaker() {
		assertEquals(List.of(part("hud.ravecraft.network.no_player"), part("hud.ravecraft.network.speakers.many", 0),
				part("hud.ravecraft.network.loose.many", 2), part("hud.ravecraft.network.length", 5)),
				NetworkSummaryText.parts(new NetworkSnapshot.Summary(false, 0, 0, 0, 0, 0, 2, 5, false)));
	}
}
