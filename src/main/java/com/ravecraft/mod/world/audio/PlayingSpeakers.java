package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.queue.PlaybackClock;
import com.ravecraft.mod.core.queue.SpeakerQueue;
import com.ravecraft.mod.core.queue.StartTimeout;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.util.Util;

/**
 * What each speaker plays now: its session, the entry and where it is in it. Memory only, keyed by the speaker id, so a
 * loaded speaker is always paused. Server thread only.
 */
final class PlayingSpeakers {
	private final Map<UUID, Playing> playingBySpeaker = new HashMap<>();
	private final PlayingLights lights = new PlayingLights();

	/** The session a speaker plays, the entry it plays and where it is in it. */
	private static final class Playing {
		final int sessionId;
		final UUID entryId;
		final PlaybackClock clock;
		final int startTick;
		final ChannelLayout layout;
		boolean heard;

		Playing(int sessionId, UUID entryId, PlaybackClock clock, int startTick, ChannelLayout layout) {
			this.sessionId = sessionId;
			this.entryId = entryId;
			this.clock = clock;
			this.startTick = startTick;
			this.layout = layout;
		}
	}

	boolean isPlaying(UUID speaker) {
		return playingBySpeaker.containsKey(speaker);
	}

	/** The speaker that plays session {@code sessionId}. */
	Optional<UUID> keyOf(int sessionId) {
		for (Map.Entry<UUID, Playing> entry : playingBySpeaker.entrySet()) {
			if (entry.getValue().sessionId == sessionId) {
				return Optional.of(entry.getKey());
			}
		}
		return Optional.empty();
	}

	/** The entry {@code speaker} plays. */
	Optional<UUID> entryOf(UUID speaker) {
		return Optional.ofNullable(playingBySpeaker.get(speaker)).map(playing -> playing.entryId);
	}

	/** The layout {@code speaker} was ordered to stream in. */
	Optional<ChannelLayout> layoutOf(UUID speaker) {
		return Optional.ofNullable(playingBySpeaker.get(speaker)).map(playing -> playing.layout);
	}

	/** The session {@code speaker} plays. */
	Optional<Integer> sessionOf(UUID speaker) {
		return Optional.ofNullable(playingBySpeaker.get(speaker)).map(playing -> playing.sessionId);
	}

	/** {@code speaker} starts playing {@code entryId} in {@code sessionId}, from {@code startMs}, at {@code tick}. */
	void put(SpeakerHandle speaker, int sessionId, UUID entryId, long startMs, int tick, ChannelLayout layout) {
		lights.started(speaker);
		playingBySpeaker.put(speaker.id(), new Playing(sessionId, entryId, new PlaybackClock(startMs, Util.getMillis()), tick, layout));
	}

	/** Forgets that {@code speaker} plays; returns whether it did. */
	boolean remove(UUID speaker) {
		lights.stopped(speaker);
		return playingBySpeaker.remove(speaker) != null;
	}

	/** An accepted chunk of {@code sessionId} proves its owner is streaming. */
	void heard(int sessionId) {
		for (Playing playing : playingBySpeaker.values()) {
			if (playing.sessionId == sessionId) {
				playing.heard = true;
				return;
			}
		}
	}

	/** The speakers whose owner sent nothing within the {@link StartTimeout}, at server tick {@code now}. */
	List<UUID> silent(int now) {
		List<UUID> silent = new ArrayList<>();
		playingBySpeaker.forEach((key, playing) -> {
			if (!playing.heard && now - playing.startTick > StartTimeout.ticks(playing.clock.startPositionMs())) {
				silent.add(key);
			}
		});
		return silent;
	}

	/** The playing speakers, copied. */
	List<UUID> speakers() {
		return List.copyOf(playingBySpeaker.keySet());
	}

	/** The {@code stored} queue of {@code speaker}, with the position estimated now while it plays the current entry. */
	SpeakerQueue liveQueue(UUID speaker, SpeakerQueue stored) {
		Playing playing = playingBySpeaker.get(speaker);
		if (playing == null || !stored.current().equals(Optional.of(playing.entryId))) {
			return stored;
		}
		return stored.withPosition(playing.clock.positionAt(Util.getMillis()));
	}
}
