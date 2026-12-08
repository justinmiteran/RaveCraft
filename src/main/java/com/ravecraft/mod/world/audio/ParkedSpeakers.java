package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.queue.SpeakerQueue;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;

/**
 * Sessions paused because their speaker's host was lost, waiting for its id to show up again: then the speaker gets its
 * queue back and, if asked, plays again. Memory only. Server thread only.
 */
public final class ParkedSpeakers {
	private final AudioParts parts;
	private final Map<UUID, Parked> parkedSessions = new HashMap<>();

	/** {@code carrier}: the player it was lost from, whose disconnect cancels {@code resume}; null otherwise. */
	private record Parked(SpeakerQueue queue, boolean resume, @Nullable UUID carrier) {}

	ParkedSpeakers(AudioParts parts) {
		this.parts = parts;
	}

	/**
	 * The parked speakers of {@code server}.
	 *
	 * @param server the server
	 * @return its parked speakers
	 */
	public static ParkedSpeakers of(MinecraftServer server) {
		return AudioParts.of(server).parked();
	}

	/** Ends the session of lost speaker {@code id}; a playing one keeps its live queue until the id shows up again. */
	void park(UUID id, @Nullable SpeakerQueue last, boolean resume, @Nullable UUID carrier) {
		boolean playing = parts.playback().isPlaying(id);
		SpeakerQueue live = parts.playback().detach(id, last != null ? last : SpeakerQueue.EMPTY);
		if (playing && last != null) {
			parkedSessions.put(id, new Parked(live, resume, carrier));
		}
	}

	/** A lost drop: gone with its stack, it stops; otherwise it pauses, and plays again once carried if picked up. */
	void settleDrop(UUID id, @Nullable SpeakerQueue last, DroppedSpeakers.@Nullable DropLoss loss) {
		if (loss == DroppedSpeakers.DropLoss.GONE) {
			parts.playback().stopAt(id);
		} else {
			park(id, last, loss == DroppedSpeakers.DropLoss.PICKED_UP, null);
		}
	}

	/**
	 * {@code handle}'s id showed up again: a session parked when it was lost gets its queue back, and plays again if
	 * asked. Returns whether it was parked.
	 */
	boolean arrived(SpeakerHandle handle) {
		Parked parked = parkedSessions.remove(handle.id());
		if (parked == null) {
			return false;
		}
		handle.setQueue(parked.queue());
		if (parked.resume()) {
			parts.playback().resume(handle);
		}
		return true;
	}

	/** Forgets the parked session of {@code id}. */
	void remove(UUID id) {
		parkedSessions.remove(id);
	}

	/** Paused speakers lost from {@code player} stay paused when it comes back: a disconnect pauses. */
	void carrierLeft(UUID player) {
		parkedSessions.replaceAll((id, parked) -> parked.resume() && player.equals(parked.carrier())
				? new Parked(parked.queue(), false, parked.carrier())
				: parked);
	}

	/**
	 * The queue a lost playing speaker was paused at, until its id shows up again; for tests and diagnostics.
	 *
	 * @param id the speaker's id
	 * @return the paused queue, or empty
	 */
	public Optional<SpeakerQueue> parkedQueue(UUID id) {
		return Optional.ofNullable(parkedSessions.get(id)).map(Parked::queue);
	}
}
