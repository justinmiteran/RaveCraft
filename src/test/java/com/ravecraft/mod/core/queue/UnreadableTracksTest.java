package com.ravecraft.mod.core.queue;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class UnreadableTracksTest {
	private final UnreadableTracks tracks = new UnreadableTracks();
	private final UUID speaker = UUID.randomUUID();
	private final UUID entry = UUID.randomUUID();

	@Test
	void aMarkedEntryIsUnreadableOnItsSpeakerOnly() {
		tracks.mark(speaker, entry);
		assertTrue(tracks.contains(speaker, entry));
		assertFalse(tracks.contains(speaker, UUID.randomUUID()));
		assertFalse(tracks.contains(UUID.randomUUID(), entry));
	}

	@Test
	void aRetriedSpeakerTriesEverythingAgain() {
		tracks.mark(speaker, entry);
		tracks.retry(speaker);
		assertFalse(tracks.contains(speaker, entry));
	}

	@Test
	void aRemovedEntryIsForgottenAlone() {
		UUID other = UUID.randomUUID();
		tracks.mark(speaker, entry);
		tracks.mark(speaker, other);
		tracks.remove(speaker, entry);
		assertFalse(tracks.contains(speaker, entry));
		assertTrue(tracks.contains(speaker, other));
	}
}
