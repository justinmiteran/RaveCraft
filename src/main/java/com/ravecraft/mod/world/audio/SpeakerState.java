package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.queue.RepeatMode;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * What the watchers of a speaker screen see.
 *
 * @param speakerId the speaker
 * @param playing whether it plays
 * @param current the entry playing or paused, or null
 * @param positionMs where in that entry, in milliseconds
 * @param entries the queue in display order
 * @param repeat the repeat mode
 * @param shuffle whether shuffle is on
 * @param volume the volume
 * @param powered whether it is on
 * @param nextRoundIndex the index of the first entry of the next round, or -1
 * @param layout the media player's channel layout, or null for any other speaker
 */
public record SpeakerState(UUID speakerId, boolean playing, @Nullable UUID current, long positionMs, List<Entry> entries,
		RepeatMode repeat, boolean shuffle, int volume, boolean powered, int nextRoundIndex,
		@Nullable ChannelLayout layout) {
	/**
	 * One entry of the queue, as a screen shows it.
	 *
	 * @param entryId the entry
	 * @param ownerName who queued it
	 * @param title its title
	 * @param playable whether that player is online and the track readable
	 * @param durationMs its length, in milliseconds
	 */
	public record Entry(UUID entryId, String ownerName, String title, boolean playable, long durationMs) {
	}

	/**
	 * Copies the entries.
	 *
	 * @param speakerId the speaker
	 * @param playing whether it plays
	 * @param current the entry playing or paused, or null
	 * @param positionMs where in that entry, in milliseconds
	 * @param entries the queue in display order
	 * @param repeat the repeat mode
	 * @param shuffle whether shuffle is on
	 * @param volume the volume
	 * @param powered whether it is on
	 * @param nextRoundIndex the index of the first entry of the next round, or -1
	 * @param layout the media player's channel layout, or null for any other speaker
	 */
	public SpeakerState {
		entries = List.copyOf(entries);
	}
}
