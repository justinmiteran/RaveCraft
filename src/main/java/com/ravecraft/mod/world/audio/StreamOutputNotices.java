package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.audio.stream.SessionNotices;
import com.ravecraft.mod.network.Net;
import com.ravecraft.mod.network.payload.StreamOutputsPayload;
import com.ravecraft.mod.world.cable.CableNetwork;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * The speakers each playing media player sounds from, told once to each player who hears it, like
 * {@link SpeakerHostNotices} which drives it: rebuilt and sent again on each change of the player's cables, speakers or
 * power, and to a new listener before its first relayed chunk. A speaker playing alone has none. Server thread.
 */
public final class StreamOutputNotices {
	private static final SessionNotices<StreamOutputsPayload> NOTICES = new SessionNotices<>();

	private StreamOutputNotices() {
	}

	/** Follows the systems of the media players: a playing one tells its listeners of its new speakers. */
	public static void init() {
		CableNetwork.onSystemChanged(StreamOutputNotices::systemChanged);
	}

	private static void systemChanged(ServerLevel level, UUID speakerId) {
		PlayerOutputs.changed(speakerId);
		if (StreamSessions.table().byKey(speakerId).isPresent()) {
			SpeakerHostNotices.notice(level.getServer(), speakerId);
		}
	}

	/** (Re)builds the notice of session {@code sessionId} when it plays on a media player. */
	static void open(int sessionId, SpeakerHandle handle) {
		if (handle.kind().isEmpty()) {
			NOTICES.open(sessionId, payloadOf(handle));
		}
	}

	/**
	 * Sends the outputs of session {@code sessionId} to {@code player} unless already told; returns whether it sent.
	 *
	 * @param player the player
	 * @param sessionId the session
	 * @return true when the notice was sent
	 */
	public static boolean tellOutputs(ServerPlayer player, int sessionId) {
		Optional<StreamOutputsPayload> notice = NOTICES.firstFor(sessionId, player.getUUID());
		notice.ifPresent(payload -> Net.send(player, payload));
		return notice.isPresent();
	}

	/**
	 * The outputs notice of session {@code sessionId}, while it plays on a media player.
	 *
	 * @param sessionId the session
	 * @return the notice, or empty
	 */
	public static Optional<StreamOutputsPayload> noticeOf(int sessionId) {
		return NOTICES.get(sessionId);
	}

	/** Session {@code sessionId} ended: drops its notice and returns everyone told about it. */
	static Set<UUID> end(int sessionId) {
		Set<UUID> reached = NOTICES.reached(sessionId);
		NOTICES.end(sessionId);
		return reached;
	}

	/** {@code player} left: tell them again if they come back while the same sessions play. */
	static void forget(UUID player) {
		NOTICES.forget(player);
	}

	/** Drops every notice and every cached player without telling anyone. */
	static void clear() {
		NOTICES.clear();
		PlayerOutputs.clear();
	}

	private static StreamOutputsPayload payloadOf(SpeakerHandle handle) {
		List<StreamOutputsPayload.Output> outputs = handle.outputs().stream()
				.flatMap(output -> output.block().map(pos -> new StreamOutputsPayload.Output(pos, output.kind())).stream())
				.toList();
		return new StreamOutputsPayload(handle.id(), handle.level().dimension(), outputs);
	}
}
