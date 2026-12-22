package com.ravecraft.mod.core.processor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ProcessorSendsTest {
	private static final ProcessorOutput LOUD = ProcessorOutput.fresh(ProcessorSource.A).withGain(6);
	private static final ProcessorOutput QUIET = ProcessorOutput.fresh(ProcessorSource.A).withGain(-6);

	@Test
	void allOutputsShareOneBudget() {
		ProcessorSends sends = new ProcessorSends(3, 20);
		assertEquals(Optional.of(new ProcessorSends.Send(0, LOUD)), sends.offer(0, LOUD, 0));
		assertEquals(Optional.empty(), sends.offer(1, LOUD, 1));
		assertEquals(Optional.empty(), sends.offer(2, LOUD, 1));
		assertEquals(Optional.empty(), sends.tick(2));
		assertEquals(Optional.of(new ProcessorSends.Send(1, LOUD)), sends.tick(3));
		assertEquals(Optional.of(new ProcessorSends.Send(2, LOUD)), sends.tick(6));
		assertEquals(Optional.empty(), sends.tick(9));
	}

	@Test
	void onlyTheLatestValueOfAnOutputGoes() {
		ProcessorSends sends = new ProcessorSends(3, 20);
		sends.offer(0, LOUD, 0);
		sends.offer(0, QUIET, 1);
		sends.offer(0, LOUD, 2);
		assertEquals(Optional.of(new ProcessorSends.Send(0, LOUD)), sends.tick(3));
		assertEquals(Optional.empty(), sends.tick(6));
	}

	@Test
	void flushSendsEverythingWaiting() {
		ProcessorSends sends = new ProcessorSends(3, 20);
		sends.offer(0, LOUD, 0);
		sends.offer(2, QUIET, 0);
		sends.offer(1, LOUD, 0);
		assertEquals(List.of(new ProcessorSends.Send(1, LOUD), new ProcessorSends.Send(2, QUIET)), sends.flush());
		assertTrue(sends.flush().isEmpty());
	}

	@Test
	void theServerValueReplacesAnOutputOnlyOnceItSettled() {
		ProcessorSends sends = new ProcessorSends(3, 20);
		ProcessorSettings local = ProcessorSettings.DEFAULT.with(0, LOUD);
		ProcessorSettings server = ProcessorSettings.DEFAULT.with(1, QUIET);
		sends.offer(0, LOUD, 0);
		ProcessorSettings early = sends.resync(local, server, 10);
		assertEquals(LOUD, early.output(0));
		assertEquals(QUIET, early.output(1));
		ProcessorSettings late = sends.resync(local, server, 20);
		assertEquals(server, late);
	}

	@Test
	void aWaitingOutputIsNeverReplaced() {
		ProcessorSends sends = new ProcessorSends(3, 20);
		sends.offer(0, QUIET, 0);
		sends.offer(1, LOUD, 0);
		ProcessorSettings local = ProcessorSettings.DEFAULT.with(1, LOUD);
		assertEquals(LOUD, sends.resync(local, ProcessorSettings.DEFAULT, 100).output(1));
	}
}
