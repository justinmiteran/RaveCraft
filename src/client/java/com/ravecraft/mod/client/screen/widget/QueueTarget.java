package com.ravecraft.mod.client.screen.widget;

import com.ravecraft.mod.client.audio.LocalPlayback;
import com.ravecraft.mod.client.screen.SpeakerStates;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/**
 * The queue of a speaker, as the library sees it: how full it is, and where its tracks go.
 *
 * @param speakerId the speaker
 * @param states the speakers' latest states
 * @param playback where this player's tracks are queued
 */
public record QueueTarget(UUID speakerId, SpeakerStates states, LocalPlayback playback) {
	/**
	 * Entries in the queue as last reported by the server.
	 *
	 * @return the number of entries
	 */
	public int queued() {
		return states.get(speakerId).map(state -> state.entries().size()).orElse(0);
	}

	/**
	 * Appends {@code tracks} to the queue.
	 *
	 * @param tracks the files to queue, in order
	 */
	public void add(List<Path> tracks) {
		playback.add(speakerId, tracks);
	}
}
