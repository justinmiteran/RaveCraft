package com.ravecraft.mod.core.acoustics.reverb;

/** When a room probe is due: the listener's space, and each speaker slot's. */
public final class ProbeSchedule {
	/** The listener's space is measured again after this many ticks even if the ear did not move. */
	public static final long LISTENER_PERIOD = 40;
	/** ... or once the ear moved this far (blocks) from where the last measure started. */
	public static final double LISTENER_MOVE = 1;
	/** A speaker's space is measured when it enters a slot, then every this many ticks. */
	public static final long SPEAKER_PERIOD = 100;

	private ProbeSchedule() {
	}

	/**
	 * Whether the listener's space is due for a new measure: never measured, moved 1 block, or 2 s old.
	 *
	 * @param started whether a measure was ever started on this grid
	 * @param tick the current tick
	 * @param startTick when the last measure started
	 * @param dx how far the ear moved since then, along x
	 * @param dy ... along y
	 * @param dz ... along z
	 * @return whether a measure should start
	 */
	public static boolean listenerDue(boolean started, long tick, long startTick, double dx, double dy, double dz) {
		if (!started || tick - startTick >= LISTENER_PERIOD) {
			return true;
		}
		return dx * dx + dy * dy + dz * dz >= LISTENER_MOVE * LISTENER_MOVE;
	}

	/**
	 * Whether a speaker slot is due for a new measure: its speaker just entered it, or it is idle and its last
	 * measure is old.
	 *
	 * @param entered whether the slot's speaker just entered it
	 * @param running whether its probe is running
	 * @param tick the current tick
	 * @param startTick when its last measure started
	 * @return whether a measure should start
	 */
	public static boolean slotDue(boolean entered, boolean running, long tick, long startTick) {
		return entered || !running && tick - startTick >= SPEAKER_PERIOD;
	}
}
