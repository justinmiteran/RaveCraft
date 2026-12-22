package com.ravecraft.mod.core.queue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The entries of each speaker whose track could not be read. They stay in the queue but are skipped, until someone
 * asks to try again: the file may only be on a drive that is not plugged in. Memory only.
 */
public final class UnreadableTracks {
	private final Map<UUID, Set<UUID>> entriesBySpeaker = new HashMap<>();

	/**
	 * The track of an entry could not be read.
	 *
	 * @param speaker the speaker
	 * @param entry the entry to skip from now on
	 */
	public void mark(UUID speaker, UUID entry) {
		entriesBySpeaker.computeIfAbsent(speaker, key -> new HashSet<>()).add(entry);
	}

	/**
	 * Whether an entry is to be skipped.
	 *
	 * @param speaker the speaker
	 * @param entry the entry
	 * @return true when its track could not be read
	 */
	public boolean contains(UUID speaker, UUID entry) {
		return entriesBySpeaker.getOrDefault(speaker, Set.of()).contains(entry);
	}

	/**
	 * Every entry of a speaker may be tried again.
	 *
	 * @param speaker the speaker
	 */
	public void retry(UUID speaker) {
		entriesBySpeaker.remove(speaker);
	}

	/**
	 * An entry left the queue.
	 *
	 * @param speaker the speaker
	 * @param entry the removed entry
	 */
	public void remove(UUID speaker, UUID entry) {
		entriesBySpeaker.computeIfPresent(speaker, (key, entries) -> {
			entries.remove(entry);
			return entries.isEmpty() ? null : entries;
		});
	}
}
