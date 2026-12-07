package com.ravecraft.mod.core.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class NetworkSummaryTextTest {
	private static NetworkSummaryText.Part part(String key, int count) {
		return new NetworkSummaryText.Part(key, OptionalInt.of(count));
	}

	private static NetworkSummaryText.Part part(String key) {
		return new NetworkSummaryText.Part(key, OptionalInt.empty());
	}

	@Test
	void playerSystemWithLooseEnd() {
		assertEquals(List.of(part("hud.ravecraft.network.player"), part("hud.ravecraft.network.speakers.many", 3),
				part("hud.ravecraft.network.loose.one", 1), part("hud.ravecraft.network.length", 42)),
				NetworkSummaryText.parts(new NetworkSnapshot.Summary(true, 3, 1, 42, false)));
	}

	@Test
	void noLooseEndIsOmittedAndPartialIsMarked() {
		assertEquals(List.of(part("hud.ravecraft.network.no_player"), part("hud.ravecraft.network.speakers.one", 1),
				part("hud.ravecraft.network.length", 18), part("hud.ravecraft.network.partial")),
				NetworkSummaryText.parts(new NetworkSnapshot.Summary(false, 1, 0, 18, true)));
	}

	@Test
	void severalLooseEndsAndNoSpeaker() {
		assertEquals(List.of(part("hud.ravecraft.network.no_player"), part("hud.ravecraft.network.speakers.many", 0),
				part("hud.ravecraft.network.loose.many", 2), part("hud.ravecraft.network.length", 5)),
				NetworkSummaryText.parts(new NetworkSnapshot.Summary(false, 0, 2, 5, false)));
	}
}
