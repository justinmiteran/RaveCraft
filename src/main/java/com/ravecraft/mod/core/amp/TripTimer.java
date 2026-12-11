package com.ravecraft.mod.core.amp;

/** Counts how long an amplifier channel has been overdriven, to trip its protection. */
public final class TripTimer {
	private static final long NOT_RUNNING = -1;
	private long start = NOT_RUNNING;

	/**
	 * Feeds the timer the channel's current demand ratio.
	 *
	 * @param ratio the demand relative to the available power
	 * @param now the current game tick
	 */
	public void update(double ratio, long now) {
		if (ratio <= PowerLoad.TRIP_RATIO) {
			start = NOT_RUNNING;
		} else if (start == NOT_RUNNING) {
			start = now;
		}
	}

	/**
	 * Whether the channel is currently over the trip ratio.
	 *
	 * @return true while the count runs
	 */
	public boolean running() {
		return start != NOT_RUNNING;
	}

	/**
	 * Whether the channel has been over the trip ratio long enough to trip.
	 *
	 * @param now the current game tick
	 * @return true once {@link PowerLoad#TRIP_TICKS} ticks have passed since the count started
	 */
	public boolean due(long now) {
		return running() && now - start >= PowerLoad.TRIP_TICKS;
	}
}
