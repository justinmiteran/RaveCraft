package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.audio.stream.SessionTable.Session;
import com.ravecraft.mod.core.queue.PlayHistory;
import com.ravecraft.mod.core.queue.QueueEntry;
import com.ravecraft.mod.core.queue.SpeakerQueue;
import com.ravecraft.mod.core.queue.UnreadableTracks;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The transport of each speaker: play, pause, stop, next, previous, remove. Picks the next playable entry (its owner
 * online, its track not known as unreadable), opens a session and orders that owner to stream it; keeps what each
 * speaker played before, for PREVIOUS. The queue lives with the speaker, read and written through its {@link SpeakerHandle}. Server thread only.
 */
public final class SpeakerTransport {
	/** Shuffles the queues. */
	static final Random RNG = new Random();
	/** Live position above which PREVIOUS restarts the current entry instead of going back. */
	private static final long PREVIOUS_RESTART_MS = 3_000;
	private final AudioParts parts;
	/** What each speaker played before, for PREVIOUS. Memory only, like {@link PlayingSpeakers}. */
	private final Map<UUID, PlayHistory> historyBySpeaker = new HashMap<>();
	/** The entries whose track could not be read: skipped, and shown greyed out, until someone presses play. */
	private final UnreadableTracks unreadable = new UnreadableTracks();

	SpeakerTransport(AudioParts parts) {
		this.parts = parts;
	}

	/**
	 * The transport of {@code server}.
	 *
	 * @param server the server
	 * @return its transport
	 */
	public static SpeakerTransport of(MinecraftServer server) {
		return AudioParts.of(server).transport();
	}

	/**
	 * Plays the current entry if playable, else the next playable one after it, {@code playable} telling which entries
	 * can stream. Pauses when nothing is playable or the speaker is off.
	 */
	void start(SpeakerHandle speaker, Predicate<QueueEntry> playable) {
		MinecraftServer server = speaker.level().getServer();
		SpeakerQueue queue = speaker.queue();
		Optional<QueueEntry> pick = speaker.powered() ? queue.nextPlayable(playable, RNG) : Optional.empty();
		ServerPlayer owner = pick.map(e -> server.getPlayerList().getPlayer(e.owner())).orElse(null);
		Optional<Session<UUID>> session = owner == null
				? Optional.empty()
				: parts.sessions().open(speaker, owner, pick.get().entryId());
		if (session.isEmpty()) {
			stop(speaker);
			parts.watchers().markDirty(speaker.id());
			return;
		}
		QueueEntry entry = pick.get();
		if (!queue.current().equals(Optional.of(entry.entryId()))) {
			queue = queue.afterAdvance(entry.entryId(), RNG);
		}
		long startMs = queue.positionMs();
		ChannelLayout layout = speaker.data().settings().layout();
		parts.playing().put(speaker, session.get().id(), entry.entryId(), startMs, server.getTickCount(), layout);
		speaker.setQueue(queue);
		// Hosts first: the owner must know where its own stream plays from before its first chunk.
		parts.hostNotices().notice(speaker.id());
		parts.notices().streamOrder(owner, new StreamOrder(session.get().id(), speaker.id(), true, entry.entryId(), startMs, layout));
		parts.nowPlaying().start(owner, session.get().id(), speaker.id(), entry);
	}

	/** Starts the current entry, or the next playable one. */
	void play(SpeakerHandle speaker) {
		start(speaker, playable(speaker, null));
	}

	/** Stops, forgets the history and empties the queue. */
	void clear(SpeakerHandle speaker) {
		stop(speaker);
		forget(speaker.id());
		speaker.setQueue(speaker.queue().clear());
	}

	/** Stops playing, storing the estimated position of the current entry. */
	void pause(SpeakerHandle speaker) {
		SpeakerQueue live = parts.playing().liveQueue(speaker.id(), speaker.queue());
		if (stop(speaker)) {
			speaker.setQueue(live);
		}
	}

	/** Ends the session and forgets that the speaker plays. Returns whether it was playing. */
	boolean stop(SpeakerHandle speaker) {
		boolean was = parts.playing().remove(speaker.id());
		parts.sessions().endAt(speaker.id());
		return was;
	}

	/** Forgets what speaker {@code speakerId} played before. */
	void forget(UUID speakerId) {
		historyBySpeaker.remove(speakerId);
		unreadable.retry(speakerId);
	}

	/**
	 * Moves past the current entry: at its natural end ({@code natural}: repeat-one replays it) or on NEXT. The entry
	 * left goes to the history. Nothing next: pauses on the current entry, from its start. Plays the next entry when
	 * the speaker was playing, or at a natural end (whose session is already closed).
	 */
	void advance(SpeakerHandle speaker, boolean natural) {
		SpeakerQueue queue = speaker.queue();
		Optional<QueueEntry> next = queue.next(playable(speaker, null), natural, RNG);
		boolean wasPlaying = stop(speaker);
		if (next.isEmpty()) {
			speaker.setQueue(queue.withPosition(0));
			return;
		}
		UUID nextId = next.get().entryId();
		queue.current().filter(current -> !current.equals(nextId)).ifPresent(current -> historyOf(speaker).push(current));
		speaker.setQueue(queue.afterAdvance(nextId, RNG));
		if (natural || wasPlaying) {
			play(speaker);
		}
	}

	/**
	 * Restarts the current entry when it has played for more than 3 s, else goes back to the latest entry of the
	 * history still queued with its owner online (the current one if none). Keeps playing or paused.
	 */
	void previous(SpeakerHandle speaker) {
		SpeakerQueue queue = parts.playing().liveQueue(speaker.id(), speaker.queue());
		Optional<UUID> target = queue.positionMs() <= PREVIOUS_RESTART_MS ? back(speaker, queue) : Optional.empty();
		if (target.isEmpty()) {
			target = queue.current();
		}
		if (target.isEmpty()) {
			return;
		}
		boolean wasPlaying = stop(speaker);
		// Going back keeps the shuffle round: the target only leaves what is still to play.
		speaker.setQueue(speaker.queue().withCurrent(target.get(), 0));
		if (wasPlaying) {
			play(speaker);
		}
	}

	/** The latest entry of the history still in {@code queue} with its owner online, popping those passed. */
	private Optional<UUID> back(SpeakerHandle speaker, SpeakerQueue queue) {
		PlayHistory history = historyOf(speaker);
		Predicate<QueueEntry> playable = playable(speaker, null);
		for (Optional<UUID> id = history.pop(); id.isPresent(); id = history.pop()) {
			if (queue.entry(id.get()).filter(playable).isPresent()) {
				return id;
			}
		}
		return Optional.empty();
	}

	/**
	 * Removes an entry and purges it from the history. Removing the current one cuts it and makes the entry that
	 * would have played next current, played if the speaker was playing.
	 */
	void removeEntry(SpeakerHandle speaker, UUID entryId) {
		SpeakerQueue queue = speaker.queue();
		PlayHistory history = historyBySpeaker.get(speaker.id());
		if (history != null) {
			history.remove(entryId);
		}
		if (!queue.current().equals(Optional.of(entryId))) {
			speaker.setQueue(queue.remove(entryId));
			return;
		}
		Optional<QueueEntry> next = queue.next(playable(speaker, null), false, RNG)
				.filter(e -> !e.entryId().equals(entryId));
		boolean wasPlaying = stop(speaker);
		if (next.isEmpty()) {
			speaker.setQueue(queue.remove(entryId));
			return;
		}
		speaker.setQueue(queue.afterAdvance(next.get().entryId(), RNG).remove(entryId));
		if (wasPlaying) {
			play(speaker);
		}
	}

	/** The track {@code entryId} of {@code speaker} cannot be read: skip it, tell its owner if known, play the next. */
	void skipUnreadable(SpeakerHandle speaker, UUID entryId, ServerPlayer owner) {
		speaker.queue().entry(entryId).ifPresent(entry -> {
			if (owner != null) {
				parts.notices().trackSkipped(owner, entry.title());
			}
		});
		unreadable.mark(speaker.id(), entryId);
		advance(speaker, true);
	}

	private PlayHistory historyOf(SpeakerHandle speaker) {
		return historyBySpeaker.computeIfAbsent(speaker.id(), key -> new PlayHistory());
	}

	/** Lets {@code speaker} try the tracks that could not be read again. */
	void retryUnreadable(SpeakerHandle speaker) {
		unreadable.retry(speaker.id());
	}

	/** What {@code speaker} can play: readable tracks whose owner is online, except {@code leaving}. */
	Predicate<QueueEntry> playable(SpeakerHandle speaker, UUID leaving) {
		MinecraftServer server = speaker.level().getServer();
		return entry -> !entry.owner().equals(leaving) && server.getPlayerList().getPlayer(entry.owner()) != null
				&& !unreadable.contains(speaker.id(), entry.entryId());
	}
}
