package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.network.payload.SpeakerCommandPayload;
import com.ravecraft.mod.world.audio.SpeakerState;
import com.ravecraft.mod.world.audio.SpeakerCommands.Command;
import com.ravecraft.mod.network.payload.SpeakerStatePayload;
import com.ravecraft.mod.network.payload.SpeakerWatchPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.util.Util;

/**
 * The latest queue state received for each speaker whose screen this player opened, and the commands sent about it.
 * The states live as long as the connection; the commands hold no state. Client thread only.
 */
public final class SpeakerStates {
	/** A state and when it arrived. */
	private record Received(SpeakerStatePayload state, long atMs) {
	}

	private final Map<UUID, Received> states = new HashMap<>();

	/**
	 * Keeps {@code state}, the latest of its speaker.
	 *
	 * @param state the speaker's new state
	 */
	public void put(SpeakerStatePayload state) {
		states.put(state.speakerId(), new Received(state, Util.getMillis()));
	}

	/**
	 * The latest state of speaker {@code speakerId}, if any.
	 *
	 * @param speakerId the speaker
	 * @return the latest state, or empty
	 */
	public Optional<SpeakerStatePayload> get(UUID speakerId) {
		return Optional.ofNullable(states.get(speakerId)).map(Received::state);
	}

	/**
	 * Where the current track is now, estimated from the last state: the server only sends changes.
	 *
	 * @param speakerId the speaker
	 * @return the estimated position in the track, in milliseconds
	 */
	public long positionMs(UUID speakerId) {
		Received received = states.get(speakerId);
		if (received == null) {
			return 0;
		}
		long elapsed = received.state().playing() ? Util.getMillis() - received.atMs() : 0;
		long position = received.state().positionMs() + Math.max(0, elapsed);
		long duration = received.state().current()
				.flatMap(id -> received.state().entries().stream().filter(e -> e.entryId().equals(id)).findFirst())
				.map(SpeakerState.Entry::durationMs).orElse(-1L);
		return clamp(position, duration);
	}

	/** {@code position} kept within {@code [0, durationMs]} when the duration is known (>= 0), unchanged otherwise. */
	static long clamp(long position, long durationMs) {
		return durationMs >= 0 ? Math.max(0, Math.min(position, durationMs)) : position;
	}

	/**
	 * Sends a command with a numeric value (seek position, volume...) when the server accepts speaker commands.
	 *
	 * @param speakerId the speaker
	 * @param command the command
	 * @param value the command's value
	 */
	public static void send(UUID speakerId, Command command, long value) {
		post(new SpeakerCommandPayload(speakerId, command, Optional.empty(), value));
	}

	/**
	 * Sends a command about no entry and without a value when the server accepts speaker commands.
	 *
	 * @param speakerId the speaker
	 * @param command the command
	 */
	public static void send(UUID speakerId, Command command) {
		send(speakerId, command, 0);
	}

	/**
	 * Sends a command about one entry when the server accepts speaker commands.
	 *
	 * @param speakerId the speaker
	 * @param command the command
	 * @param entryId the entry it is about
	 */
	public static void send(UUID speakerId, Command command, UUID entryId) {
		send(speakerId, command, entryId, 0);
	}

	/**
	 * Sends a command about one entry with a numeric value (MOVE's index) when the server accepts speaker commands.
	 *
	 * @param speakerId the speaker
	 * @param command the command
	 * @param entryId the entry it is about
	 * @param value the command's value
	 */
	public static void send(UUID speakerId, Command command, UUID entryId, long value) {
		post(new SpeakerCommandPayload(speakerId, command, Optional.of(entryId), value));
	}

	/**
	 * Starts or stops watching speaker {@code speakerId}'s state, when the server accepts it.
	 *
	 * @param speakerId the speaker
	 * @param watching true while its screen is open
	 */
	public static void watch(UUID speakerId, boolean watching) {
		if (ClientPlayNetworking.canSend(SpeakerWatchPayload.TYPE)) {
			ClientPlayNetworking.send(new SpeakerWatchPayload(speakerId, watching));
		}
	}

	private static void post(SpeakerCommandPayload payload) {
		if (ClientPlayNetworking.canSend(SpeakerCommandPayload.TYPE)) {
			ClientPlayNetworking.send(payload);
		}
	}

	/**
	 * Forgets the state of speaker {@code speakerId}.
	 *
	 * @param speakerId the speaker
	 */
	public void forget(UUID speakerId) {
		states.remove(speakerId);
	}
}
