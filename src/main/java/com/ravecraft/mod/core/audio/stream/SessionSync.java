package com.ravecraft.mod.core.audio.stream;

import java.util.List;

/**
 * When the outputs of one session start, keep going or restart together. Pure rules: the client feeds them the state
 * of each output's source.
 */
public final class SessionSync {
	private SessionSync() {
	}

	/**
	 * The state of one output's source.
	 *
	 * @param started whether it has played
	 * @param stopped whether it stopped (ran dry once started)
	 * @param firstBlock the number of the first block it still holds
	 * @param queued how many blocks it holds
	 */
	public record Source(boolean started, boolean stopped, long firstBlock, int queued) {
		/** Whether it played and ran out of blocks. */
		boolean dry() {
			return started && stopped;
		}
	}

	/** What to do with the sources of a session. */
	public enum Step {
		/** Leave them be: they play, or a new one joins the others. */
		KEEP,
		/** None has played: start them all at once. */
		START,
		/** One ran dry: restart them all at once, from the same block. */
		RESTART
	}

	/**
	 * A sample offset in a block.
	 *
	 * @param block the block
	 * @param sampleOffset the sample in it
	 */
	public record Join(long block, int sampleOffset) {}

	/**
	 * What to do with the sources of a session.
	 *
	 * @param sources its sources
	 * @return the step
	 */
	public static Step next(List<Source> sources) {
		if (sources.stream().anyMatch(Source::dry)) {
			return Step.RESTART;
		}
		boolean none = !sources.isEmpty() && sources.stream().noneMatch(Source::started);
		return none ? Step.START : Step.KEEP;
	}

	/**
	 * Where every source restarts: after the furthest block that a dry source played, if it is still kept.
	 *
	 * @param sources the sources of the session
	 * @param oldest the oldest block still kept
	 * @param next the next block to pull
	 * @return the number of the block to restart at
	 */
	public static long restartBlock(List<Source> sources, long oldest, long next) {
		long furthest = sources.stream().filter(Source::dry).mapToLong(source -> source.firstBlock() + source.queued())
				.max().orElse(next);
		return Math.clamp(furthest, oldest, next);
	}

	/**
	 * Where a joining source starts, from what a source already playing plays.
	 *
	 * @param firstBlock the first block the playing source holds
	 * @param sampleOffset the sample it plays, counted from the start of {@code firstBlock}
	 * @param blockSamples the samples in a block
	 * @return the block and the sample in it
	 */
	public static Join join(long firstBlock, int sampleOffset, int blockSamples) {
		return new Join(firstBlock + Math.floorDiv(sampleOffset, blockSamples), Math.floorMod(sampleOffset, blockSamples));
	}
}
