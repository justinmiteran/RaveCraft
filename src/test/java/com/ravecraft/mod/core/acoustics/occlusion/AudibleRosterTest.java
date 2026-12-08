package com.ravecraft.mod.core.acoustics.occlusion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AudibleRosterTest {
	/** A stream: compared by identity, keyed by its id. */
	private record Stream(String id) {
		@Override
		public boolean equals(Object other) {
			return this == other;
		}

		@Override
		public int hashCode() {
			return System.identityHashCode(this);
		}
	}

	private final AudibleRoster<String, Stream> roster = new AudibleRoster<>();

	private Set<String> update(Stream... streams) {
		return roster.update(List.of(streams), Stream::id);
	}

	@Test
	void newKeysAreAlive() {
		assertEquals(Set.of("a", "b"), update(new Stream("a"), new Stream("b")));
	}

	@Test
	void sameStreamStaysAlive() {
		Stream a = new Stream("a");
		update(a);
		assertEquals(Set.of("a"), update(a));
	}

	@Test
	void replacedStreamIsLeftOutOnce() {
		Stream b = new Stream("b");
		update(new Stream("a"), b);
		assertEquals(Set.of("b"), update(new Stream("a"), b));
	}

	@Test
	void replacedStreamIsAliveTheTickAfter() {
		update(new Stream("a"));
		Stream replacement = new Stream("a");
		assertEquals(Set.of(), update(replacement));
		assertEquals(Set.of("a"), update(replacement));
	}

	@Test
	void getFindsThisTicksStream() {
		update(new Stream("a"));
		Stream now = new Stream("a");
		update(now);
		assertSame(now, roster.get("a"));
		assertNull(roster.get("b"));
	}

	@Test
	void clearForgetsEverything() {
		update(new Stream("a"));
		roster.clear();
		assertNull(roster.get("a"));
		assertEquals(Set.of("a"), update(new Stream("a")));
	}
}
