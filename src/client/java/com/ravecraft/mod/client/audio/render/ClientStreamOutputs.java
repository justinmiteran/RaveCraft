package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.network.payload.StreamOutputsPayload;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The speakers each media player heard by this client sounds from, as the server last said
 * ({@link StreamOutputsPayload}). Lives as long as the connection. Client thread only.
 */
public final class ClientStreamOutputs {
	/** Players kept at most; the oldest told is forgotten first (a player still playing is told again on change). */
	private static final int MAX_PLAYERS = 256;
	private final Map<UUID, StreamOutputsPayload> outputs = new LinkedHashMap<>();

	/**
	 * Records the outputs of media player {@code notice.speakerId()}, dropping the oldest beyond the cap.
	 *
	 * @param notice the notice
	 */
	public void put(StreamOutputsPayload notice) {
		outputs.remove(notice.speakerId());
		outputs.put(notice.speakerId(), notice);
		if (outputs.size() > MAX_PLAYERS) {
			Iterator<UUID> oldest = outputs.keySet().iterator();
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
	public Optional<StreamOutputsPayload> get(UUID speakerId) {
		return Optional.ofNullable(outputs.get(speakerId));
	}
}
