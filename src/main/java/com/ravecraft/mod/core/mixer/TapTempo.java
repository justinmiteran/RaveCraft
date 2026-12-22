package com.ravecraft.mod.core.mixer;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.OptionalInt;

/** Works out a delay's time from presses in time with the music: the mean of the last gaps. A long pause starts again. */
public final class TapTempo {
	private static final int GAPS = 4;

	private final Deque<Long> presses = new ArrayDeque<>();

	/**
	 * Counts a press.
	 *
	 * @param nowMs when, in milliseconds
	 * @return the time it sets, in milliseconds; empty after a first press
	 */
	public OptionalInt tap(long nowMs) {
		if (!presses.isEmpty() && nowMs - presses.getLast() > EffectSettings.MAX_TIME) {
			presses.clear();
		}
		presses.addLast(nowMs);
		if (presses.size() > GAPS + 1) {
			presses.removeFirst();
		}
		if (presses.size() == 1) {
			return OptionalInt.empty();
		}
		long mean = Math.round((double) (nowMs - presses.getFirst()) / (presses.size() - 1));
		return OptionalInt.of(Math.clamp(mean, EffectSettings.MIN_TIME, EffectSettings.MAX_TIME));
	}
}
