package com.ravecraft.mod.core.speaker;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** The hoists linked to a remote. */
public final class HoistLinks {
	/** The most hoists one remote moves. */
	public static final int MAX = 8;
	/** How far a linked hoist may be from the player, in blocks. */
	public static final int RANGE = 64;

	private HoistLinks() {
	}

	/**
	 * Links a hoist, or unlinks it when it already was.
	 *
	 * @param <T> what names a hoist
	 * @param linked the hoists linked so far
	 * @param hoist the hoist
	 * @return the hoists linked now, empty when there is no room for one more
	 */
	public static <T> Optional<List<T>> toggle(List<T> linked, T hoist) {
		if (linked.contains(hoist)) {
			return Optional.of(linked.stream().filter(other -> !other.equals(hoist)).toList());
		}
		return linked.size() < MAX ? Optional.of(Stream.concat(linked.stream(), Stream.of(hoist)).toList()) : Optional.empty();
	}
}
