package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.audio.stream.SessionNotices;
import com.ravecraft.mod.core.queue.QueueEntry;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * What each open session plays, told once to each player who hears it: the owner when it starts, a listener before
 * its first relayed chunk (so players walking into range mid-track learn it too). Server thread only.
 */
public final class NowPlaying {
	private final AudioParts parts;
	private final SessionNotices<NowPlayingNotice> sessionNotices = new SessionNotices<>();

	NowPlaying(AudioParts parts) {
		this.parts = parts;
	}

	/**
	 * The nowPlaying of {@code server}.
	 *
	 * @param server the server
	 * @return its nowPlaying
	 */
	public static NowPlaying of(MinecraftServer server) {
		return AudioParts.of(server).nowPlaying();
	}

	/**
	 * Session {@code sessionId} starts streaming {@code entry}: remembers it and tells the owner.
	 *
	 * @param owner the player streaming
	 * @param sessionId the session
	 * @param speakerId the speaker
	 * @param entry the entry played
	 */
	public void start(ServerPlayer owner, int sessionId, UUID speakerId, QueueEntry entry) {
		sessionNotices.open(sessionId, NowPlayingNotice.of(sessionId, speakerId, entry));
		tell(owner, sessionId);
	}

	/**
	 * Tells {@code player} what session {@code sessionId} plays, unless they were already told.
	 *
	 * @param player the player
	 * @param sessionId the session
	 */
	public void tell(ServerPlayer player, int sessionId) {
		sessionNotices.firstFor(sessionId, player.getUUID()).ifPresent(notice -> parts.notices().nowPlaying(player, notice));
	}

	/**
	 * The notice of session {@code sessionId}, while it plays.
	 *
	 * @param sessionId the session
	 * @return the notice, or empty
	 */
	public Optional<NowPlayingNotice> noticeOf(int sessionId) {
		return sessionNotices.get(sessionId);
	}

	/**
	 * {@code player} left: tell them again if they come back while the same sessions play.
	 *
	 * @param player the player who left
	 */
	public void forget(UUID player) {
		sessionNotices.forget(player);
	}

	/**
	 * Session {@code sessionId} stopped: forgets its notice.
	 *
	 * @param sessionId the session
	 */
	public void end(int sessionId) {
		sessionNotices.end(sessionId);
	}
}
