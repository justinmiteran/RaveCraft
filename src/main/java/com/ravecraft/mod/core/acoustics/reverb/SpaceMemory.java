package com.ravecraft.mod.core.acoustics.reverb;

import java.util.HashMap;
import java.util.Map;

/**
 * Whether each audible speaker is in the listener's space, with hysteresis on what it was last tick. Not
 * thread-safe.
 *
 * @param <K> the key of a speaker
 */
public final class SpaceMemory<K> {
	private Map<K, Boolean> was = new HashMap<>();
	private Map<K, Boolean> now = new HashMap<>();

	/**
	 * Whether speaker {@code key} is in the listener's space this tick, remembered for the next.
	 *
	 * @param key the speaker
	 * @param known whether its occlusion is known
	 * @param lossDb its occlusion loss, in decibels
	 * @param sameSpaceLossDb the threshold, in decibels
	 * @return true when it shares the listener's space
	 */
	public boolean same(K key, boolean known, double lossDb, double sameSpaceLossDb) {
		Boolean before = was.get(key);
		boolean same = before == null
				? SpaceSlots.sameSpace(known, lossDb, sameSpaceLossDb)
				: SpaceSlots.sameSpace(known, lossDb, sameSpaceLossDb, before);
		now.put(key, same);
		return same;
	}

	/** This tick becomes the previous one; a speaker not seen this tick is forgotten. */
	public void endTick() {
		Map<K, Boolean> swap = was;
		was = now;
		now = swap;
		now.clear();
	}

	/** Forgets both ticks. */
	public void clear() {
		was.clear();
		now.clear();
	}
}
