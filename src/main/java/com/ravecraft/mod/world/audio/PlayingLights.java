package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.world.cable.CableNetwork;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Tells the cables which placed media players play a track, so their amplifiers light their signal. Remembers where
 * each one was when it started: when it stops, its host may already be gone or out of reach.
 */
final class PlayingLights {
	private final Map<UUID, Spot> spots = new HashMap<>();

	/** Where a playing media player stands. */
	private record Spot(ServerLevel level, BlockPos pos) {
	}

	/** {@code speaker} starts a track; only a placed one has cables. */
	void started(SpeakerHandle speaker) {
		if (speaker.host() instanceof SpeakerHost.Block block) {
			Spot spot = new Spot(speaker.level(), block.pos());
			spots.put(speaker.id(), spot);
			CableNetwork.get(spot.level()).devices().playing(spot.pos(), true);
		}
	}

	/** {@code speaker} stops; nothing happens when it was not a placed one. */
	void stopped(UUID speaker) {
		Spot spot = spots.remove(speaker);
		if (spot != null) {
			CableNetwork.get(spot.level()).devices().playing(spot.pos(), false);
		}
	}
}
