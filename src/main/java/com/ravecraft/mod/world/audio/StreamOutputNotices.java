package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.audio.stream.SessionNotices;
import com.ravecraft.mod.world.cable.CableSystemChanged;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The speakers each playing media player sounds from, told once to each player who hears it, like
 * {@link SpeakerHostNotices} which drives it: rebuilt and sent again on each change of the player's cables, speakers or
 * power, and to a new listener before its first relayed chunk. A speaker playing alone has none. Server thread.
 */
public final class StreamOutputNotices {
	private final AudioParts parts;
	private final SessionNotices<StreamOutputsNotice> sessionNotices = new SessionNotices<>();

	StreamOutputNotices(AudioParts parts) {
		this.parts = parts;
	}

	/**
	 * The outputNotices of {@code server}.
	 *
	 * @param server the server
	 * @return its outputNotices
	 */
	public static StreamOutputNotices of(MinecraftServer server) {
		return AudioParts.of(server).outputNotices();
	}

	/** Follows the systems of the media players: a playing one tells its listeners of its new speakers. */
	public static void init() {
		CableSystemChanged.EVENT.register((level, speakerId) -> of(level.getServer()).systemChanged(speakerId));
	}

	/** The system of media player {@code speakerId} changed: looks its speakers up again and tells its listeners. */
	void systemChanged(UUID speakerId) {
		parts.outputs().changed(speakerId);
		if (parts.sessions().table().byKey(speakerId).isPresent()) {
			parts.hostNotices().notice(speakerId);
		}
	}

	/** (Re)builds the notice of session {@code sessionId} when it plays on a media player. */
	void open(int sessionId, SpeakerHandle handle) {
		if (handle.kind().isEmpty()) {
			sessionNotices.open(sessionId, noticeOf(handle));
		}
	}

	/**
	 * Sends the outputs of session {@code sessionId} to {@code player} unless already told; returns whether it sent.
	 *
	 * @param player the player
	 * @param sessionId the session
	 * @return true when the notice was sent
	 */
	public boolean tellOutputs(ServerPlayer player, int sessionId) {
		Optional<StreamOutputsNotice> notice = sessionNotices.firstFor(sessionId, player.getUUID());
		notice.ifPresent(outputs -> parts.notices().streamOutputs(player, outputs));
		return notice.isPresent();
	}

	/**
	 * The outputs notice of session {@code sessionId}, while it plays on a media player.
	 *
	 * @param sessionId the session
	 * @return the notice, or empty
	 */
	public Optional<StreamOutputsNotice> noticeOf(int sessionId) {
		return sessionNotices.get(sessionId);
	}

	/** Session {@code sessionId} ended: drops its notice and returns everyone told about it. */
	Set<UUID> end(int sessionId) {
		Set<UUID> reached = sessionNotices.reached(sessionId);
		sessionNotices.end(sessionId);
		return reached;
	}

	/** {@code player} left: tell them again if they come back while the same sessions play. */
	void forget(UUID player) {
		sessionNotices.forget(player);
	}

	private StreamOutputsNotice noticeOf(SpeakerHandle handle) {
		List<StreamOutputsNotice.Output> outputs = handle.outputs().stream()
				.flatMap(output -> output.block().map(pos -> new StreamOutputsNotice.Output(pos, output.kind(), output.channel(),
						output.gainDb(), output.drive(), output.paths(), output.band(), output.facing())).stream())
				.toList();
		return new StreamOutputsNotice(handle.id(), handle.level().dimension(), outputs);
	}
}
