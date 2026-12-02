package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.queue.QueueEntry;
import java.util.UUID;

/**
 * What session {@code sessionId} plays, as each player hearing it is told once.
 *
 * @param sessionId the session
 * @param speakerId the speaker
 * @param entryId the queue entry played
 * @param title its title
 * @param ownerName the name of the player who queued it
 */
public record NowPlayingNotice(int sessionId, UUID speakerId, UUID entryId, String title, String ownerName) {
	/**
	 * The notice of {@code entry} played by session {@code sessionId}.
	 *
	 * @param sessionId the session
	 * @param speakerId the speaker
	 * @param entry the entry played
	 * @return the notice
	 */
	public static NowPlayingNotice of(int sessionId, UUID speakerId, QueueEntry entry) {
		return new NowPlayingNotice(sessionId, speakerId, entry.entryId(), entry.title(), entry.ownerName());
	}
}
