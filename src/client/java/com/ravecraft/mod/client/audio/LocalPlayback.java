package com.ravecraft.mod.client.audio;

import com.ravecraft.mod.client.audio.stream.NowPlayingToasts;
import com.ravecraft.mod.client.audio.stream.ReceivedStreams;
import com.ravecraft.mod.client.audio.stream.StreamEmitter;
import com.ravecraft.mod.client.library.Library;
import com.ravecraft.mod.client.library.OffThread;
import com.ravecraft.mod.client.library.TrackInfos;
import com.ravecraft.mod.client.library.TrackTableStore;
import com.ravecraft.mod.core.audio.tags.TrackInfo;
import com.ravecraft.mod.core.library.AudioFiles;
import com.ravecraft.mod.core.queue.QueueEntry;
import com.ravecraft.mod.core.queue.SpeakerQueue;
import com.ravecraft.mod.network.payload.QueueAddPayload;
import com.ravecraft.mod.network.payload.StreamClosePayload;
import com.ravecraft.mod.network.payload.StreamOrderPayload;
import com.ravecraft.mod.network.payload.StreamResultPayload;
import com.ravecraft.mod.network.payload.StreamStartedPayload;
import com.ravecraft.mod.world.audio.SpeakerCommands;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/**
 * This player's side of the shared queues: adds local tracks to a speaker's queue (sending ids and titles, never
 * paths), and streams them when the server orders it. Lives as long as the connection. Client thread only.
 */
public final class LocalPlayback {
	/** One {@link QueueAddPayload} every 5 ticks: the server accepts at most 4 per second. */
	private static final int TICKS_PER_BATCH = 5;
	private final Map<Integer, StreamEmitter> emitters = new HashMap<>();
	private final Deque<QueueAddPayload> pending = new ArrayDeque<>();
	/** Adds whose tags are read, waiting for the earlier ones so the queue keeps the order of the calls. */
	private final Map<Long, Runnable> ready = new HashMap<>();
	private final ReceivedStreams receivedStreams;
	private final NowPlayingToasts toasts;
	private final TrackTableStore trackTable;
	private final TrackInfos trackInfos;
	private long nextTicket;
	private long nextToApply;
	/** Bumped on leaving the world, so reads still running then are dropped. */
	private int addEpoch;
	private int cooldown;

	/**
	 * The local playback of a connection, whose streams this player also hears through {@code receivedStreams}.
	 *
	 * @param receivedStreams the streams this client hears
	 * @param toasts the "Now playing" toasts, told when a session ends
	 * @param library the player's library: which file each queued entry plays, and the info of the tracks
	 */
	public LocalPlayback(ReceivedStreams receivedStreams, NowPlayingToasts toasts, Library library) {
		this.receivedStreams = receivedStreams;
		this.toasts = toasts;
		this.trackTable = library.trackTable();
		this.trackInfos = library.trackInfos();
	}

	/**
	 * Appends {@code tracks} (at most a full queue) to the queue of speaker {@code speakerId}. The tags are read off
	 * the client thread; calls are enqueued in the order they were made even when their reads finish out of order.
	 *
	 * @param speakerId the speaker
	 * @param tracks the files to queue, in order
	 */
	public void add(UUID speakerId, List<Path> tracks) {
		if (tracks.isEmpty() || !ClientPlayNetworking.canSend(QueueAddPayload.TYPE)) {
			return;
		}
		List<Path> capped = List.copyOf(tracks.subList(0, Math.min(tracks.size(), SpeakerQueue.MAX_ENTRIES)));
		int epoch = addEpoch;
		// One ticket and one read task per chunk: the first chunk reaches the server after about MAX_ENTRIES reads
		// instead of after the whole folder, and the tickets keep the chunks in order.
		for (int from = 0; from < capped.size(); from += QueueAddPayload.MAX_ENTRIES) {
			List<Path> chunk = capped.subList(from, Math.min(capped.size(), from + QueueAddPayload.MAX_ENTRIES));
			List<Optional<TrackInfo>> known = chunk.stream().map(trackInfos::cached).toList();
			long ticket = nextTicket++;
			OffThread.run(() -> {
				List<String> titles = new ArrayList<>(chunk.size());
				for (int i = 0; i < chunk.size(); i++) {
					Path track = chunk.get(i);
					titles.add(titleOf(track, known.get(i).orElseGet(() -> TrackInfos.readNow(track))));
				}
				return titles;
			}, titles -> finishAdd(epoch, ticket, speakerId, chunk, titles), () -> finishAdd(epoch, ticket, speakerId, chunk, fallbackTitles(chunk, known)));
		}
	}

	/** Runs the adds that are ready, strictly in ticket order. Client thread. */
	private void finishAdd(int epoch, long ticket, UUID speakerId, List<Path> tracks, List<String> titles) {
		if (epoch != addEpoch) {
			return; // left the world meanwhile
		}
		ready.put(ticket, () -> enqueue(speakerId, tracks, titles));
		Runnable next;
		while ((next = ready.remove(nextToApply)) != null) {
			nextToApply++;
			next.run();
		}
	}

	/** Registers {@code tracks} under fresh entry ids and asks the server to queue them on speaker {@code speakerId}. */
	private void enqueue(UUID speakerId, List<Path> tracks, List<String> titles) {
		Map<UUID, Path> registered = new LinkedHashMap<>();
		List<SpeakerCommands.NewEntry> batch = new ArrayList<>();
		for (int i = 0; i < tracks.size(); i++) {
			UUID id = UUID.randomUUID();
			registered.put(id, tracks.get(i));
			batch.add(new SpeakerCommands.NewEntry(id, titles.get(i)));
			if (batch.size() == QueueAddPayload.MAX_ENTRIES) {
				pending.add(new QueueAddPayload(speakerId, batch));
				batch = new ArrayList<>();
			}
		}
		if (!batch.isEmpty()) {
			pending.add(new QueueAddPayload(speakerId, batch));
		}
		trackTable.register(registered);
		sendPending();
	}

	/** The title shown to everyone: "Artist — Title" from the tags, otherwise the file name without its extension. */
	static String titleOf(Path track, TrackInfo info) {
		return info.queueTitle(AudioFiles.baseName(track), QueueEntry.MAX_TITLE);
	}

	/** When reading fails: the cached tags where there are some, the file name otherwise. */
	private static List<String> fallbackTitles(List<Path> tracks, List<Optional<TrackInfo>> known) {
		List<String> titles = new ArrayList<>(tracks.size());
		for (int i = 0; i < tracks.size(); i++) {
			titles.add(titleOf(tracks.get(i), known.get(i).orElseGet(() -> TrackInfo.empty(""))));
		}
		return titles;
	}

	/** Sends the next queued addition once the cooldown is over; each client tick. */
	public void sendPending() {
		if (cooldown > 0) {
			cooldown--;
			return;
		}
		QueueAddPayload next = pending.poll();
		if (next != null) {
			ClientPlayNetworking.send(next);
			cooldown = TICKS_PER_BATCH - 1;
		}
	}

	/** Leaving the world: the server already ends everything, so nothing is sent. */
	public void stopAll() {
		emitters.values().forEach(StreamEmitter::cancel);
		emitters.clear();
		pending.clear();
		ready.clear();
		addEpoch++;
		nextToApply = nextTicket;
		cooldown = 0;
	}

	/**
	 * The server orders this player to stream one of its queued tracks (start), or to stop it.
	 *
	 * @param order the server's order
	 */
	public void onOrder(StreamOrderPayload order) {
		int id = order.sessionId();
		if (!order.start()) {
			StreamEmitter emitter = emitters.remove(id);
			if (emitter != null) {
				emitter.cancel();
			}
			receivedStreams.end(id, false);
			toasts.onSessionEnd(id);
			return;
		}
		Optional<Path> track = trackTable.resolve(order.entryId()).filter(Files::isReadable);
		if (track.isEmpty()) {
			ClientPlayNetworking.send(new StreamResultPayload(id));
			return;
		}
		StreamEmitter previous = emitters.remove(id);
		if (previous != null) {
			previous.cancel();
		}
		StreamEmitter emitter = new StreamEmitter(id, track.get(), order.positionMs(), order.layout(),
				new StreamEmitter.Callbacks(durationMs -> ClientPlayNetworking.send(new StreamStartedPayload(id, durationMs)),
						() -> finished(id), e -> failed(id),
						(frames, seq, channels) -> receivedStreams.echo(id, order.speakerId(), seq, channels, frames)));
		emitters.put(id, emitter);
		emitter.start();
	}

	private void finished(int id) {
		if (emitters.remove(id) != null) {
			receivedStreams.end(id, true);
			toasts.onSessionEnd(id);
			ClientPlayNetworking.send(new StreamClosePayload(id, true));
		}
	}

	private void failed(int id) {
		if (emitters.remove(id) != null) {
			receivedStreams.end(id, false);
			toasts.onSessionEnd(id);
			ClientPlayNetworking.send(new StreamResultPayload(id));
		}
	}
}
