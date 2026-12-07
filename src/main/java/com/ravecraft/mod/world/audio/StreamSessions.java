package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.core.audio.stream.SessionTable;
import com.ravecraft.mod.core.audio.stream.SessionTable.Session;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The stream sessions of the running server: at most one per speaker id, each streaming one queue entry from its
 * owner's PC. Only {@link SpeakerPlayback} opens them. Server thread only; sessions live in memory.
 */
public final class StreamSessions {
	private final AudioParts parts;
	private final MinecraftServer server;
	private final SessionTable<UUID> sessionTable = new SessionTable<>();
	/** The queue entry each open session streams, so stop orders can name it. */
	private final Map<Integer, UUID> entryBySession = new HashMap<>();

	StreamSessions(AudioParts parts) {
		this.parts = parts;
		this.server = parts.server();
	}

	/**
	 * The sessions of {@code server}.
	 *
	 * @param server the server
	 * @return its sessions
	 */
	public static StreamSessions of(MinecraftServer server) {
		return AudioParts.of(server).sessions();
	}

	/**
	 * Read access for the relay and the tests.
	 *
	 * @return the session table
	 */
	public SessionTable<UUID> table() {
		return sessionTable;
	}

	/**
	 * Opens a session for {@code owner} to stream {@code entryId} into the powered speaker {@code handle}, cutting any
	 * other stream there. Distance does not matter: the owner may be anywhere. Sends no order.
	 *
	 * @param handle the speaker
	 * @param owner the player streaming
	 * @param entryId the entry it is about, or empty
	 * @return the new session, or empty
	 */
	public Optional<Session<UUID>> open(SpeakerHandle handle, ServerPlayer owner, UUID entryId) {
		if (!handle.powered()) {
			return Optional.empty();
		}
		endAt(handle.id());
		Session<UUID> session = sessionTable.open(handle.id(), owner.getUUID()).session();
		entryBySession.put(session.id(), entryId);
		return Optional.of(session);
	}

	/**
	 * Ends the session of speaker {@code speakerId}, if any, cutting it at once everywhere.
	 *
	 * @param speakerId the speaker
	 * @return the ended session, or empty
	 */
	public Optional<Session<UUID>> endAt(UUID speakerId) {
		Optional<Session<UUID>> ended = sessionTable.endByKey(speakerId);
		ended.ifPresent(s -> notifyEnded(s, true, false));
		return ended;
	}

	/**
	 * Ends session {@code id} at the request of its owner; requests from anyone else are ignored and return empty.
	 * When the track {@code finished}, listeners play their buffered tail before stopping.
	 *
	 * @param id the session id
	 * @param requester the player asking
	 * @param finished true at the natural end
	 * @return the ended session, or empty
	 */
	public Optional<Session<UUID>> close(int id, ServerPlayer requester, boolean finished) {
		Optional<Session<UUID>> session = sessionTable.byId(id);
		if (session.isEmpty() || !session.get().owner().equals(requester.getUUID())) {
			return Optional.empty();
		}
		sessionTable.endById(id);
		notifyEnded(session.get(), false, finished);
		return session;
	}

	/**
	 * Ends every session of a player who left, without telling them.
	 *
	 * @param owner the player streaming
	 * @return the ended sessions
	 */
	public List<Session<UUID>> endByOwner(UUID owner) {
		List<Session<UUID>> ended = sessionTable.endByOwner(owner);
		ended.forEach(s -> notifyEnded(s, false, false));
		return ended;
	}

	/**
	 * Tells everyone who may hear the session that it is over (the players told its host, and those tracking the
	 * speaker when it is still reachable), and its owner to stop when asked to.
	 */
	private void notifyEnded(Session<UUID> session, boolean tellOwner, boolean drain) {
		parts.nowPlaying().end(session.id());
		Set<UUID> told = parts.hostNotices().end(session.id());
		UUID entryId = entryBySession.remove(session.id());
		if (tellOwner && entryId != null) {
			ServerPlayer owner = server.getPlayerList().getPlayer(session.owner());
			if (owner != null) {
				parts.notices().streamOrder(owner, new StreamOrder(session.id(), session.key(), false, entryId, 0, ChannelLayout.MONO));
			}
		}
		Set<ServerPlayer> hearers = new LinkedHashSet<>();
		parts.hosts().handle(session.key()).ifPresent(handle -> hearers.addAll(parts.hostNotices().hearers(handle)));
		for (UUID id : told) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player != null) {
				hearers.add(player);
			}
		}
		for (ServerPlayer player : hearers) {
			if (!player.getUUID().equals(session.owner())) {
				parts.notices().sessionEnd(player, session.id(), drain);
			}
		}
	}
}
