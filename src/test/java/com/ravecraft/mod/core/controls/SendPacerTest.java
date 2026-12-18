package com.ravecraft.mod.core.controls;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class SendPacerTest {
	private static final int INTERVAL = 5;

	@Test
	void aFirstChangeGoesAtOnce() {
		SendPacer<String> pacer = new SendPacer<>(INTERVAL);
		assertEquals(Optional.of("a"), pacer.offer("a", 100));
	}

	@Test
	void changesWithinTheIntervalWaitAndOnlyTheLastOneGoes() {
		SendPacer<String> pacer = new SendPacer<>(INTERVAL);
		pacer.offer("a", 100);
		assertEquals(Optional.empty(), pacer.offer("b", 101));
		assertEquals(Optional.empty(), pacer.offer("c", 102));
		assertEquals(Optional.empty(), pacer.tick(104));
		assertEquals(Optional.of("c"), pacer.tick(105));
		assertEquals(Optional.empty(), pacer.tick(110));
	}

	@Test
	void aChangeAfterTheIntervalGoesAtOnce() {
		SendPacer<String> pacer = new SendPacer<>(INTERVAL);
		pacer.offer("a", 100);
		assertEquals(Optional.of("b"), pacer.offer("b", 105));
	}

	@Test
	void flushSendsWhatWaitsOnlyOnce() {
		SendPacer<String> pacer = new SendPacer<>(INTERVAL);
		pacer.offer("a", 100);
		pacer.offer("b", 101);
		assertEquals(Optional.of("b"), pacer.flush());
		assertEquals(Optional.empty(), pacer.flush());
		assertEquals(Optional.empty(), pacer.tick(200));
	}

	@Test
	void aSteadyDragSendsOncePerInterval() {
		SendPacer<Integer> pacer = new SendPacer<>(INTERVAL);
		int sent = 0;
		for (int tick = 0; tick < 20; tick++) {
			sent += pacer.offer(tick, tick).isPresent() ? 1 : 0;
			sent += pacer.tick(tick).isPresent() ? 1 : 0;
		}
		assertEquals(4, sent);
	}
}
