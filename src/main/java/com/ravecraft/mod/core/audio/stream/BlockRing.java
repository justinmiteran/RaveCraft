package com.ravecraft.mod.core.audio.stream;

import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * The last {@link #SIZE} blocks of one session, numbered from 0: each block is pulled once from the playout and given
 * to every output, so outputs that started late or restarted read the same audio as the others.
 */
public final class BlockRing {
	/** Blocks kept. */
	public static final int SIZE = 8;

	private final Supplier<PcmBlock> pull;
	private final PcmBlock[] blocks = new PcmBlock[SIZE];
	private long next;

	/**
	 * A ring that pulls its blocks from {@code pull}, in order.
	 *
	 * @param pull gives the next block of the session
	 */
	public BlockRing(Supplier<PcmBlock> pull) {
		this.pull = pull;
	}

	/**
	 * The number of the next block to pull.
	 *
	 * @return the number after the newest block
	 */
	public long next() {
		return next;
	}

	/**
	 * The number of the oldest block still kept.
	 *
	 * @return the oldest number, 0 before the ring is full
	 */
	public long oldest() {
		return Math.max(0, next - SIZE);
	}

	/**
	 * Block {@code number}, pulling what is missing up to it.
	 *
	 * @param number the block
	 * @return the block, or null when it is older than the ring
	 */
	public @Nullable PcmBlock block(long number) {
		while (next <= number) {
			blocks[Math.floorMod(next, SIZE)] = pull.get();
			next++;
		}
		return number < oldest() ? null : blocks[Math.floorMod(number, SIZE)];
	}
}
