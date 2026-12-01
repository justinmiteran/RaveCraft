package com.ravecraft.mod.core.acoustics.reverb;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Chooses which speakers' spaces occupy the two speaker-reverb slots (S1, S2). */
public final class SpaceSlots {
	public static final int SLOTS = 2;

	private SpaceSlots() {
	}

	/**
	 * The loudest keys with a gain above zero, one per slot: a key of {@code previous} still selected keeps its slot;
	 * the others fill the free slots in loudness order. Ties go to the smaller key.
	 *
	 * @param <K> the key of a session, or of one output of a session
	 * @param outsideGains the gain of each key outside the listener's space
	 * @param previous the last assignment, possibly shorter than {@link #SLOTS}
	 * @return the key of each slot, or null, {@link #SLOTS} long
	 */
	public static <K extends Comparable<K>> List<@Nullable K> assign(Map<K, Double> outsideGains,
			List<@Nullable K> previous) {
		List<K> unplaced = ranked(outsideGains);
		List<@Nullable K> result = new ArrayList<>(Collections.<@Nullable K>nCopies(SLOTS, null));
		for (int i = 0; i < Math.min(SLOTS, previous.size()); i++) {
			K p = previous.get(i);
			if (p != null && unplaced.remove(p)) {
				result.set(i, p);
			}
		}
		int free = 0;
		for (K key : unplaced) {
			while (result.get(free) != null) {
				free++;
			}
			result.set(free, key);
		}
		return result;
	}

	/** The keys with a gain above zero, loudest first then smallest, at most one per slot. */
	private static <K extends Comparable<K>> List<K> ranked(Map<K, Double> outsideGains) {
		List<Map.Entry<K, Double>> ranked = new ArrayList<>();
		for (Map.Entry<K, Double> e : outsideGains.entrySet()) {
			Double g = e.getValue();
			if (g != null && g > 0 && !Double.isNaN(g)) {
				ranked.add(e);
			}
		}
		ranked.sort(Map.Entry.<K, Double>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()));
		List<K> keys = new ArrayList<>();
		for (int j = 0; j < Math.min(SLOTS, ranked.size()); j++) {
			keys.add(ranked.get(j).getKey());
		}
		return keys;
	}

	/**
	 * True when the occlusion is unknown or its loss is below the same-space threshold.
	 *
	 * @param occlusionKnown true once the speaker has been traced
	 * @param occlusionLossDb the occlusion loss, in decibels
	 * @param sameSpaceLossDb the threshold, in decibels
	 * @return true when the speaker shares the listener's space
	 */
	public static boolean sameSpace(boolean occlusionKnown, double occlusionLossDb, double sameSpaceLossDb) {
		return !occlusionKnown || occlusionLossDb < sameSpaceLossDb;
	}

	/**
	 * Same-space test with a 1 dB hysteresis: a speaker already in the listener's space stays there until its loss
	 * reaches {@code threshold + 1}, and joins only below {@code threshold - 1}. Unknown occlusion counts as same.
	 *
	 * @param occlusionKnown true once the speaker has been traced
	 * @param occlusionLossDb the occlusion loss, in decibels
	 * @param sameSpaceLossDb the threshold, in decibels
	 * @param wasSame true when the speaker was in the listener's space
	 * @return true when the speaker shares the listener's space
	 */
	public static boolean sameSpace(boolean occlusionKnown, double occlusionLossDb, double sameSpaceLossDb,
			boolean wasSame) {
		if (!occlusionKnown) {
			return true;
		}
		return wasSame ? occlusionLossDb < sameSpaceLossDb + 1 : occlusionLossDb < sameSpaceLossDb - 1;
	}
}
