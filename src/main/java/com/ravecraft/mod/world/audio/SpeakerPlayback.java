package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.core.audio.stream.SessionTable.Session;
import com.ravecraft.mod.core.queue.SpeakerQueue;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Plays the shared queues as the streams and the speakers' lives go: moves on when a stream ends, fails or its owner
 * leaves, and pauses or resumes a speaker that is switched off, carried away or back. What plays lives in
 * {@link PlayingSpeakers}; the commands live in {@link SpeakerTransport}. Server thread only.
 */
public final class SpeakerPlayback {
	private final AudioParts parts;
	private final MinecraftServer server;

	SpeakerPlayback(AudioParts parts) {
		this.parts = parts;
		this.server = parts.server();
	}

	/**
	 * The playback of {@code server}.
	 *
	 * @param server the server
	 * @return its playback
	 */
	public static SpeakerPlayback of(MinecraftServer server) {
		return AudioParts.of(server).playback();
	}

	/**
	 * The owner's client opened the track of its session, which lasts {@code durationMs} (negative: unknown). Only
	 * the player streaming the current session of a speaker is heard.
	 *
	 * @param player the owner
	 * @param sessionId the session
	 * @param durationMs the track's length, in milliseconds
	 */
	public void onStreamStarted(ServerPlayer player, int sessionId, long durationMs) {
		Optional<UUID> key = parts.playing().keyOf(sessionId);
		if (durationMs < 0 || key.isEmpty()) {
			return;
		}
		boolean owner = parts.sessions().table().byId(sessionId).map(s -> s.owner().equals(player.getUUID())).orElse(false);
		if (!owner) {
			return;
		}
		UUID entryId = parts.playing().entryOf(key.get()).orElseThrow();
		parts.hosts().handle(key.get())
				.ifPresent(speaker -> speaker.setQueue(speaker.queue().withDuration(entryId, durationMs)));
	}

	// --- Session outcomes --------------------------------------------------------------------------------------

	/**
	 * The owner closed its session: at the natural end ({@code finished}), or on a decoding failure.
	 *
	 * @param player the owner
	 * @param sessionId the session
	 * @param finished true at the natural end
	 */
	public void onStreamClose(ServerPlayer player, int sessionId, boolean finished) {
		if (!finished) {
			onStreamResult(player, sessionId);
			return;
		}
		Optional<UUID> key = parts.playing().keyOf(sessionId);
		if (key.isEmpty()) {
			parts.sessions().close(sessionId, player, true);
			return;
		}
		if (parts.sessions().close(sessionId, player, true).isEmpty()) {
			return;
		}
		parts.playing().remove(key.get());
		parts.hosts().handle(key.get()).ifPresent(speaker -> parts.transport().advance(speaker, true));
	}

	/**
	 * The owner cannot find or read the track of its session: drop it and tell them.
	 *
	 * @param player the owner
	 * @param sessionId the session
	 */
	public void onStreamResult(ServerPlayer player, int sessionId) {
		Optional<UUID> key = parts.playing().keyOf(sessionId);
		if (key.isEmpty() || parts.sessions().close(sessionId, player, false).isEmpty()) {
			return;
		}
		dropUnreadable(key.get(), player);
	}

	/**
	 * An accepted chunk proves the owner is streaming.
	 *
	 * @param sessionId the session
	 */
	public void onChunk(int sessionId) {
		parts.playing().heard(sessionId);
	}

	/**
	 * Treats sessions whose owner never sent anything as unreadable tracks. Iterates only the playing speakers.
	 */
	public void tick() {
		for (UUID key : parts.playing().silent(server.getTickCount())) {
			Optional<Session<UUID>> session = parts.playing().sessionOf(key).flatMap(id -> parts.sessions().table().byId(id));
			ServerPlayer owner = session.map(s -> server.getPlayerList().getPlayer(s.owner())).orElse(null);
			parts.sessions().endAt(key);
			dropUnreadable(key, owner);
		}
	}

	/** The current track of speaker {@code key} cannot be read: remove it, tell its owner, play the next. */
	private void dropUnreadable(UUID key, ServerPlayer owner) {
		Optional<UUID> entryId = parts.playing().entryOf(key);
		parts.playing().remove(key);
		Optional<SpeakerHandle> found = parts.hosts().handle(key);
		if (entryId.isPresent() && found.isPresent()) {
			parts.transport().dropUnreadable(found.get(), entryId.get(), owner);
		}
	}

	// --- Players and lifecycle ---------------------------------------------------------------------------------

	/**
	 * A player joined: their entries are playable again, which watchers should see. Never resumes playback.
	 *
	 * @param player the player who joined
	 */
	public void onJoin(ServerPlayer player) {
		parts.watchers().markAllDirty();
	}

	/**
	 * A player left: their sessions end and those speakers move on to the next playable entry.
	 *
	 * @param player the player who left
	 */
	public void onDisconnect(UUID player) {
		for (Session<UUID> session : parts.sessions().endByOwner(player)) {
			if (parts.playing().sessionOf(session.key()).equals(Optional.of(session.id()))) {
				parts.playing().remove(session.key());
				parts.hosts().handle(session.key()).ifPresent(speaker ->
						parts.transport().start(speaker, parts.transport().onlinePlayers(speaker, player)));
			}
		}
		parts.watchers().markAllDirty();
	}

	/**
	 * Speaker {@code speakerId} is switched off: stop, remembering where the track was. Safe to call on a speaker that
	 * is not playing, or that is not loaded (then only its session ends).
	 *
	 * @param speakerId the speaker
	 */
	public void pauseAt(UUID speakerId) {
		parts.hosts().handle(speakerId).ifPresentOrElse(parts.transport()::pause, () -> {
			parts.playing().remove(speakerId);
			parts.sessions().endAt(speakerId);
		});
	}

	/**
	 * The speaker leaves the world with its holder (its carrier disconnects): stop, writing where the track was
	 * where it lives, and forget what it played before. Takes a handle built directly: the registry may no longer
	 * resolve a host that is leaving.
	 *
	 * @param speaker the speaker
	 */
	public void pauseRemoved(SpeakerHandle speaker) {
		parts.transport().pause(speaker);
		parts.transport().forget(speaker.id());
	}

	/**
	 * Speaker {@code speakerId} is gone for good (destroyed, despawned): end its session and forget its history.
	 *
	 * @param speakerId the speaker
	 */
	public void stopAt(UUID speakerId) {
		parts.playing().remove(speakerId);
		parts.transport().forget(speakerId);
		parts.sessions().endAt(speakerId);
	}

	/**
	 * The host of speaker {@code speakerId} is out of reach (a chest, an unloaded chunk): end its session and return
	 * {@code lastStored}, its last known queue, at the position the track is at now, for when it shows up again.
	 *
	 * @param speakerId the speaker
	 * @param lastStored its last known queue
	 * @return the queue at the position reached
	 */
	public SpeakerQueue detach(UUID speakerId, SpeakerQueue lastStored) {
		SpeakerQueue live = liveQueue(speakerId, lastStored);
		parts.playing().remove(speakerId);
		parts.sessions().endAt(speakerId);
		return live;
	}

	/**
	 * A speaker paused by losing its host is back: play from the stored position, when powered.
	 *
	 * @param speaker the speaker
	 */
	public void resume(SpeakerHandle speaker) {
		if (speaker.powered() && !isPlaying(speaker.id())) {
			parts.transport().play(speaker);
		}
	}

	/**
	 * The server is stopping: pause everything before the world is saved.
	 */
	public void pauseAll() {
		for (UUID key : parts.playing().speakers()) {
			parts.hosts().handle(key).ifPresentOrElse(parts.transport()::pause, () -> parts.playing().remove(key));
		}
	}

	// --- Reading -----------------------------------------------------------------------------------------------

	/**
	 * Whether speaker {@code speakerId} plays a session now.
	 *
	 * @param speakerId the speaker
	 * @return true while it plays
	 */
	public boolean isPlaying(UUID speakerId) {
		return parts.playing().isPlaying(speakerId);
	}

	/**
	 * The layout speaker {@code speakerId}'s owner was last ordered to stream in.
	 *
	 * @param speakerId the speaker
	 * @return the layout, empty when it plays nothing
	 */
	public Optional<ChannelLayout> orderLayout(UUID speakerId) {
		return parts.playing().layoutOf(speakerId);
	}

	/**
	 * The {@code stored} queue of speaker {@code speakerId}, with the position estimated now while it plays: what
	 * should be copied into a dropped item or a save.
	 *
	 * @param speakerId the speaker
	 * @param stored the queue stored with the speaker
	 * @return the queue
	 */
	public SpeakerQueue liveQueue(UUID speakerId, SpeakerQueue stored) {
		return parts.playing().liveQueue(speakerId, stored);
	}
}
