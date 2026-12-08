package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.queue.QueueEntry;
import com.ravecraft.mod.core.queue.SpeakerQueue;
import com.ravecraft.mod.world.audio.SpeakerState.Entry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Who has which speaker's screen open. They alone receive its {@link SpeakerState}: once on opening, then
 * after each change, at most once per tick. A watcher who can no longer control the speaker (gone, or out of reach)
 * is dropped and told to close the screen. Server thread only.
 */
public final class SpeakerWatchers {
	private final AudioParts parts;
	private final MinecraftServer server;
	private final Map<UUID, Set<UUID>> watchersBySpeaker = new HashMap<>();
	private final Set<UUID> dirtySpeakers = new HashSet<>();

	SpeakerWatchers(AudioParts parts) {
		this.parts = parts;
		this.server = parts.server();
	}

	/**
	 * The watchers of {@code server}.
	 *
	 * @param server the server
	 * @return its watchers
	 */
	public static SpeakerWatchers of(MinecraftServer server) {
		return AudioParts.of(server).watchers();
	}

	/**
	 * {@code player} opened ({@code open}) or closed the screen of speaker {@code speakerId}; opening needs control of
	 * it.
	 *
	 * @param player the player
	 * @param speakerId the speaker
	 * @param open true when the screen opened
	 */
	public void watch(ServerPlayer player, UUID speakerId, boolean open) {
		if (!open) {
			unwatch(speakerId, player.getUUID());
			return;
		}
		if (parts.hosts().handle(speakerId).filter(h -> h.canControl(player)).isPresent()) {
			watchersBySpeaker.computeIfAbsent(speakerId, k -> new HashSet<>()).add(player.getUUID());
			dirtySpeakers.add(speakerId);
		} else {
			// Unknown or out of reach: no state will ever come, so the screen must not stay open empty.
			parts.notices().speakerClosed(player, speakerId);
		}
	}

	/**
	 * Speaker {@code speakerId} changed: its watchers get its state at the next flush.
	 *
	 * @param speakerId the speaker
	 */
	public void markDirty(UUID speakerId) {
		if (watchersBySpeaker.containsKey(speakerId)) {
			dirtySpeakers.add(speakerId);
		}
	}

	/**
	 * Whether speaker {@code speakerId} has a state waiting to be sent to its watchers.
	 *
	 * @param speakerId the speaker
	 * @return true when a state waits
	 */
	public boolean isDirty(UUID speakerId) {
		return dirtySpeakers.contains(speakerId);
	}

	/**
	 * Whether {@code player} has the screen of speaker {@code speakerId} open; for tests and diagnostics.
	 *
	 * @param speakerId the speaker
	 * @param player the player
	 * @return true when the screen is open
	 */
	public boolean isWatching(UUID speakerId, UUID player) {
		Set<UUID> watchers = watchersBySpeaker.get(speakerId);
		return watchers != null && watchers.contains(player);
	}

	/** Every watched speaker changed, such as when a player joins or leaves. */
	public void markAllDirty() {
		dirtySpeakers.addAll(watchersBySpeaker.keySet());
	}

	/**
	 * Sends each changed speaker's state to its watchers. Called once per server tick.
	 */
	public void flush() {
		if (dirtySpeakers.isEmpty()) {
			return;
		}
		for (UUID id : dirtySpeakers) {
			Set<UUID> watchers = watchersBySpeaker.get(id);
			if (watchers == null) {
				continue;
			}
			Optional<SpeakerHandle> handle = parts.hosts().handle(id);
			SpeakerState state = handle.map(this::stateOf).orElse(null);
			for (Iterator<UUID> it = watchers.iterator(); it.hasNext(); ) {
				ServerPlayer player = server.getPlayerList().getPlayer(it.next());
				if (player == null) {
					it.remove();
				} else if (state == null || !handle.get().canControl(player)) {
					it.remove();
					parts.notices().speakerClosed(player, id);
				} else {
					parts.notices().speakerState(player, state);
				}
			}
			if (watchers.isEmpty()) {
				watchersBySpeaker.remove(id);
			}
		}
		dirtySpeakers.clear();
	}

	/**
	 * {@code player} left: it watches nothing any more.
	 *
	 * @param player the player
	 */
	public void forget(UUID player) {
		watchersBySpeaker.values().forEach(set -> set.remove(player));
		watchersBySpeaker.values().removeIf(Set::isEmpty);
	}

	private void unwatch(UUID speakerId, UUID player) {
		Set<UUID> watchers = watchersBySpeaker.get(speakerId);
		if (watchers != null && watchers.remove(player) && watchers.isEmpty()) {
			watchersBySpeaker.remove(speakerId);
		}
	}

	/**
	 * What watchers of {@code speaker} see.
	 *
	 * @param speaker the speaker
	 * @return the state
	 */
	private SpeakerState stateOf(SpeakerHandle speaker) {
		SpeakerQueue queue = parts.playback().liveQueue(speaker.id(), speaker.queue());
		MinecraftServer server = speaker.level().getServer();
		List<Entry> entries = new ArrayList<>();
		for (QueueEntry entry : queue.displayOrder()) {
			boolean online = server.getPlayerList().getPlayer(entry.owner()) != null;
			entries.add(new Entry(entry.entryId(), entry.ownerName(), entry.title(), online, entry.durationMs()));
		}
		return new SpeakerState(speaker.id(), parts.playback().isPlaying(speaker.id()), queue.current().orElse(null),
				queue.positionMs(), entries,
				queue.repeat(), queue.shuffle(), speaker.data().settings().volume(), speaker.powered(),
				queue.nextRoundIndex(), speaker.kind().isPresent() ? null : speaker.data().settings().layout());
	}
}
