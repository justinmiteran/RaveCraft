package com.ravecraft.mod.core.audio.stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class BlockRingTest {
	private final AtomicInteger pulls = new AtomicInteger();
	private final BlockRing ring = new BlockRing(() -> new PcmBlock(1, new byte[] {(byte) pulls.getAndIncrement()}));

	@Test
	void pullsEachBlockOnce() {
		assertSame(ring.block(0), ring.block(0));
		assertEquals(1, pulls.get());
		assertEquals(1, ring.next());
	}

	@Test
	void numbersFollowEachOther() {
		assertEquals(3, ring.block(3).pcm()[0]);
		assertEquals(4, pulls.get());
		assertEquals(2, ring.block(2).pcm()[0]);
	}

	@Test
	void forgetsBlocksOlderThanEight() {
		ring.block(8);
		assertNull(ring.block(0));
		assertEquals(1, ring.oldest());
		assertEquals(1, ring.block(1).pcm()[0]);
		assertEquals(9, pulls.get());
	}
}
