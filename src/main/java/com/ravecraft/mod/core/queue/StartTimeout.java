package com.ravecraft.mod.core.queue;

/**
 * How long a speaker waits for the first chunk of a session before treating its track as unreadable. Counted in server
 * ticks, not wall time, so a lagging server does not drop a track whose chunks it has not processed yet.
 */
public final class StartTimeout {
	/** The wait from the start of a track: 10 s. */
	public static final int BASE_TICKS = 200;
	/**
	 * Resuming at a position, the owner first decodes and drops everything before it, assumed at least 50 times faster
	 * than real time: the wait grows by one tick per 2.5 s of position.
	 */
	private static final long SKIPPED_MS_PER_TICK = 2_500;

	private StartTimeout() {
	}

	/**
	 * The wait for a session that starts at {@code startPositionMs}.
	 *
	 * @param startPositionMs where the track starts, in milliseconds
	 * @return the wait, in server ticks
	 */
	public static long ticks(long startPositionMs) {
		return BASE_TICKS + startPositionMs / SKIPPED_MS_PER_TICK;
	}
}
