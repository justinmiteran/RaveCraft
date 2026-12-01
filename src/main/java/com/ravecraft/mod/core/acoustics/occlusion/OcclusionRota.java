package com.ravecraft.mod.core.acoustics.occlusion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which streams get their occlusion traced on a tick: each stream is refreshed every {@value #PERIOD} ticks, on a
 * slot handed out round-robin when it is first seen. A new stream is traced at once, and a stream whose trace ran out
 * of budget goes first on the next tick. Not thread-safe.
 *
 * @param <K> the key of a stream
 */
public final class OcclusionRota<K> {
	/** Ticks between two traces of the same stream. */
	public static final int PERIOD = 5;

	private final Map<K, Integer> slots = new HashMap<>();
	private final Set<K> unfinished = new LinkedHashSet<>();
	private int nextSlot;

	/**
	 * The ids due on {@code tick}, among {@code audibleByGain} (loudest first): the ids never picked before, then those
	 * left unfinished, then those whose slot is {@code tick % PERIOD}, each in that list's order.
	 *
	 * @param audibleByGain the audible ids, loudest first
	 * @param tick the current tick
	 * @return the ids to trace this tick
	 */
	public List<K> pick(List<K> audibleByGain, long tick) {
		Set<K> due = new LinkedHashSet<>();
		for (K id : audibleByGain) {
			if (!slots.containsKey(id)) {
				slots.put(id, nextSlot);
				nextSlot = (nextSlot + 1) % PERIOD;
				due.add(id);
			}
		}
		Set<K> audible = Set.copyOf(audibleByGain);
		for (K id : unfinished) {
			if (audible.contains(id)) {
				due.add(id);
			}
		}
		unfinished.clear();
		int slot = (int) Math.floorMod(tick, (long) PERIOD);
		for (K id : audibleByGain) {
			if (slots.get(id) == slot) {
				due.add(id);
			}
		}
		return new ArrayList<>(due);
	}

	/**
	 * The trace of {@code id} did not finish this tick: it goes first on the next one.
	 *
	 * @param id the stream's id
	 */
	public void unfinished(K id) {
		unfinished.add(id);
	}

	/**
	 * Drops every id not in {@code alive}; one that comes back later counts as new.
	 *
	 * @param alive the ids still audible
	 */
	public void forget(Set<K> alive) {
		slots.keySet().retainAll(alive);
		unfinished.retainAll(alive);
	}
}
