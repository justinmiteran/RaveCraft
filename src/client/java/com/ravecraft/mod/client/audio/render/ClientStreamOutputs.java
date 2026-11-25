package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.network.payload.StreamOutputsPayload;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/**
 * The speakers each media player heard by this client sounds from, as the server last said
 * ({@link StreamOutputsPayload}). Forgotten with the hosts, on disconnect. Client thread only.
 */
public final class ClientStreamOutputs {
	/** Players kept at most; the oldest told is forgotten first (a player still playing is told again on change). */
	private static final int MAX_PLAYERS = 256;
	private static final Map<UUID, StreamOutputsPayload> OUTPUTS = new LinkedHashMap<>();

	private ClientStreamOutputs() {
	}

	/** Receives the outputs notices from the server. */
	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(StreamOutputsPayload.TYPE, (payload, context) -> put(payload));
	}

	/**
	 * Records the outputs of media player {@code outputs.speakerId()}, dropping the oldest beyond the cap.
	 *
	 * @param outputs the notice
	 */
	public static void put(StreamOutputsPayload outputs) {
		OUTPUTS.remove(outputs.speakerId());
		OUTPUTS.put(outputs.speakerId(), outputs);
		if (OUTPUTS.size() > MAX_PLAYERS) {
			Iterator<UUID> oldest = OUTPUTS.keySet().iterator();
			oldest.next();
			oldest.remove();
		}
	}

	/**
	 * The last outputs received for media player {@code speakerId}, if any.
	 *
	 * @param speakerId the media player
	 * @return the notice, or empty
	 */
	public static Optional<StreamOutputsPayload> get(UUID speakerId) {
		return Optional.ofNullable(OUTPUTS.get(speakerId));
	}

	/** Forgets every player. */
	public static void clear() {
		OUTPUTS.clear();
	}
}
