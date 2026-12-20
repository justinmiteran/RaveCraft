package com.ravecraft.mod.core.queue;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class QueueEntryTest {
	private static QueueEntry entry(String title) {
		return new QueueEntry(UUID.randomUUID(), UUID.randomUUID(), "Steve", title);
	}

	@Test
	void titleLosesFormatCodesAndControlCharacters() {
		assertEquals("klLive set", entry("§k§lLive\u0000 se\nt").title());
	}

	@Test
	void titleIsCutAfterCleaning() {
		String title = "§".repeat(10) + "a".repeat(QueueEntry.MAX_TITLE + 5);
		assertEquals(QueueEntry.MAX_TITLE, entry(title).title().length());
	}
}
