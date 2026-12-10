package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.block.MediaPlayerBlock;
import com.ravecraft.mod.world.cable.CableNetwork;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Tells the cables which placed media players play a track, so their amplifiers light their signal, and moves the
 * level bars on the player's screen. Remembers where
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
			show(spot, true);
		}
	}

	/** {@code speaker} stops; nothing happens when it was not a placed one. */
	void stopped(UUID speaker) {
		Spot spot = spots.remove(speaker);
		if (spot != null) {
			show(spot, false);
		}
	}

	/** Tells the cables, and sets the player's screen if it is still there; the server pauses everything before it saves. */
	private static void show(Spot spot, boolean playing) {
		CableNetwork.get(spot.level()).devices().playing(spot.pos(), playing);
		if (!spot.level().isLoaded(spot.pos())) {
			return;
		}
		BlockState state = spot.level().getBlockState(spot.pos());
		if (state.getBlock() instanceof MediaPlayerBlock && state.getValue(MediaPlayerBlock.PLAYING) != playing) {
			spot.level().setBlock(spot.pos(), state.setValue(MediaPlayerBlock.PLAYING, playing), Block.UPDATE_CLIENTS);
		}
	}
}
