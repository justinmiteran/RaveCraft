package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.audio.stream.SessionNotices;
import com.ravecraft.mod.core.audio.stream.SessionTable.Session;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * Where each open session's speaker is, its volume and power, told once to each player who hears it: rebuilt and sent
 * again to everyone hearing it on each change, and to a new listener before its first relayed chunk. Server thread.
 */
public final class SpeakerHostNotices {
	private final AudioParts parts;
	private final MinecraftServer server;
	private final SessionNotices<SpeakerHostNotice> sessionNotices = new SessionNotices<>();

	SpeakerHostNotices(AudioParts parts) {
		this.parts = parts;
		this.server = parts.server();
	}

	/**
	 * The hostNotices of {@code server}.
	 *
	 * @param server the server
	 * @return its hostNotices
	 */
	public static SpeakerHostNotices of(MinecraftServer server) {
		return AudioParts.of(server).hostNotices();
	}

	/**
	 * (Re)builds the host notice of speaker {@code speakerId} while it plays, and sends it to the players tracking it
	 * and to the session owner. Called when the session starts and when the host, volume or power change; a no-op
	 * when it does not play or its host is not reachable. A media player also sends its outputs, to the players
	 * tracking each of them.
	 *
	 * @param speakerId the speaker
	 */
	public void notice(UUID speakerId) {
		Optional<Session<UUID>> session = parts.sessions().table().byKey(speakerId);
		Optional<SpeakerHandle> handle = parts.hosts().handle(speakerId);
		if (session.isEmpty() || handle.isEmpty()) {
			return;
		}
		int sessionId = session.get().id();
		sessionNotices.open(sessionId, noticeOf(handle.get()));
		parts.outputNotices().open(sessionId, handle.get());
		Set<ServerPlayer> hearers = hearers(handle.get());
		ServerPlayer owner = server.getPlayerList().getPlayer(session.get().owner());
		if (owner != null) {
			hearers.add(owner);
		}
		for (ServerPlayer player : hearers) {
			tellHost(player, sessionId);
			parts.outputNotices().tellOutputs(player, sessionId);
		}
	}

	/** The players tracking {@code handle}'s speaker or one of its outputs. */
	Set<ServerPlayer> hearers(SpeakerHandle handle) {
		Set<ServerPlayer> hearers = new LinkedHashSet<>(handle.trackers());
		for (SpeakerOutput output : handle.outputs()) {
			hearers.addAll(handle.trackers(output));
		}
		return hearers;
	}

	/**
	 * Sends the host of session {@code sessionId} to {@code player} unless already told; returns whether it sent.
	 *
	 * @param player the player
	 * @param sessionId the session
	 * @return true when the notice was sent
	 */
	public boolean tellHost(ServerPlayer player, int sessionId) {
		Optional<SpeakerHostNotice> notice = sessionNotices.firstFor(sessionId, player.getUUID());
		notice.ifPresent(host -> parts.notices().speakerHost(player, host));
		return notice.isPresent();
	}

	/**
	 * The host notice of session {@code sessionId}, while it plays.
	 *
	 * @param sessionId the session
	 * @return the notice, or empty
	 */
	public Optional<SpeakerHostNotice> noticeOf(int sessionId) {
		return sessionNotices.get(sessionId);
	}

	/** Session {@code sessionId} ended: drops its notice and returns everyone told about it, who may be hearing it. */
	Set<UUID> end(int sessionId) {
		Set<UUID> reached = new HashSet<>(sessionNotices.reached(sessionId));
		reached.addAll(parts.outputNotices().end(sessionId));
		sessionNotices.end(sessionId);
		return reached;
	}

	/**
	 * {@code player} left: tell them again if they come back while the same sessions play.
	 *
	 * @param player the player
	 */
	public void forget(UUID player) {
		sessionNotices.forget(player);
		parts.outputNotices().forget(player);
	}

	/** Where {@code handle}'s speaker is, as its listeners need it, with its kind, volume and power. */
	private SpeakerHostNotice noticeOf(SpeakerHandle handle) {
		int volume = handle.data().settings().volume();
		boolean powered = handle.powered();
		SpeakerKind kind = handle.kind().orElse(null);
		return switch (handle.host()) {
			case SpeakerHost.Block block -> new SpeakerHostNotice(handle.id(), block.dimension(), block.pos(),
					SpeakerHostNotice.NO_ENTITY, kind, null, volume, powered);
			case SpeakerHost.Carrier carrier -> new SpeakerHostNotice(handle.id(), carrier.dimension(), null,
					entityId(handle.level().getServer().getPlayerList().getPlayer(carrier.player())), kind,
					carrier.place(), volume, powered);
			case SpeakerHost.Dropped dropped -> new SpeakerHostNotice(handle.id(), dropped.dimension(), null,
					entityId(handle.level().getEntity(dropped.entity())), kind, null, volume, powered);
		};
	}

	private int entityId(@Nullable Entity entity) {
		return entity != null ? entity.getId() : SpeakerHostNotice.NO_ENTITY;
	}
}
