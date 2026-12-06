package com.ravecraft.mod.core.acoustics.occlusion;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * The audible streams of this tick and the last, by key, to notice a stream that replaced another under the same
 * key: it is left out of the live keys once, so that it comes back as new and is traced at once instead of waiting
 * for the old one's slot. Streams are compared by identity. Not thread-safe.
 *
 * @param <K> the key of a stream
 * @param <S> a stream
 */
public final class AudibleRoster<K, S> {
	private Map<K, S> now = new HashMap<>();
	private Map<K, S> previous = new HashMap<>();

	/**
	 * Takes this tick's audible streams.
	 *
	 * @param loudestFirst the streams of this tick
	 * @param key the key of a stream
	 * @return the keys still the same stream, or new
	 */
	public Set<K> update(List<S> loudestFirst, Function<S, K> key) {
		Map<K, S> swap = previous;
		previous = now;
		now = swap;
		now.clear();
		Set<K> alive = new HashSet<>();
		for (S stream : loudestFirst) {
			K id = key.apply(stream);
			now.put(id, stream);
			S before = previous.get(id);
			if (before == null || before == stream) {
				alive.add(id);
			}
		}
		return alive;
	}

	/**
	 * This tick's stream under {@code key}.
	 *
	 * @param key the key
	 * @return the stream, or null
	 */
	public @Nullable S get(K key) {
		return now.get(key);
	}

	/** Forgets both ticks. */
	public void clear() {
		now.clear();
		previous.clear();
	}
}
