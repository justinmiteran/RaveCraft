package com.ravecraft.mod.core.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Keys waiting a number of ticks each. Starting a key that already waits starts its wait again.
 *
 * @param <K> the keys
 */
public final class Countdown<K> {
	private final Map<K, Integer> left = new HashMap<>();

	/**
	 * Makes {@code key} wait {@code ticks} ticks from now.
	 *
	 * @param key the key
	 * @param ticks how many calls to {@link #tick()} give it back, at least one
	 */
	public void start(K key, int ticks) {
		left.put(key, Math.max(1, ticks));
	}

	/**
	 * Counts one tick.
	 *
	 * @return the keys whose wait ends with this tick, now forgotten
	 */
	public List<K> tick() {
		List<K> due = new ArrayList<>();
		Iterator<Map.Entry<K, Integer>> waiting = left.entrySet().iterator();
		while (waiting.hasNext()) {
			Map.Entry<K, Integer> entry = waiting.next();
			if (entry.getValue() <= 1) {
				due.add(entry.getKey());
				waiting.remove();
			} else {
				entry.setValue(entry.getValue() - 1);
			}
		}
		return due;
	}

	/** Forgets every key. */
	public void clear() {
		left.clear();
	}
}
