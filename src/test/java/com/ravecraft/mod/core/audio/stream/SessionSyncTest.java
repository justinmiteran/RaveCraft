package com.ravecraft.mod.core.audio.stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.audio.stream.SessionSync.Join;
import com.ravecraft.mod.core.audio.stream.SessionSync.Source;
import com.ravecraft.mod.core.audio.stream.SessionSync.Step;
import java.util.List;
import org.junit.jupiter.api.Test;

class SessionSyncTest {
	private static final Source NEW = new Source(false, false, 0, 4);
	private static final Source PLAYING = new Source(true, false, 10, 4);
	private static final Source DRY = new Source(true, true, 14, 0);

	@Test
	void startsTogetherWhenNoneHasStarted() {
		assertEquals(Step.START, SessionSync.next(List.of(NEW, NEW)));
	}

	@Test
	void keepsGoingWhileAllPlayOrOneJoins() {
		assertEquals(Step.KEEP, SessionSync.next(List.of(PLAYING, PLAYING)));
		assertEquals(Step.KEEP, SessionSync.next(List.of(PLAYING, NEW)));
		assertEquals(Step.KEEP, SessionSync.next(List.of()));
	}

	@Test
	void oneDrySourceRestartsAll() {
		assertEquals(Step.RESTART, SessionSync.next(List.of(PLAYING, DRY)));
	}

	@Test
	void restartsAtTheFurthestBlockStillInTheRing() {
		BlockRing ring = new BlockRing(() -> new PcmBlock(1, new byte[0]));
		ring.block(13);
		assertEquals(14, SessionSync.restartBlock(List.of(PLAYING, DRY), ring));
		ring.block(40);
		assertEquals(33, SessionSync.restartBlock(List.of(DRY), ring));
	}

	@Test
	void joinsInTheBlockTheReferencePlays() {
		assertEquals(new Join(10, 4799), SessionSync.join(10, 4799, 4800));
		assertEquals(new Join(12, 100), SessionSync.join(10, 9700, 4800));
	}
}
