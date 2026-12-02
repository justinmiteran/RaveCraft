package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.blockentity.LinkedSpeakerBlockEntity;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.acoustics.radiation.SpeakerGroups;
import com.ravecraft.mod.core.cable.SpeakerPlace;
import com.ravecraft.mod.world.cable.CableNetwork;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The loaded speakers of each media player, kept until its cables, speakers or power change. Server thread. */
final class PlayerOutputs {
	private static final Map<UUID, Cached> CACHE = new HashMap<>();

	/**
	 * The outputs of the player at {@code pos} in {@code dimension}, with the size of the group of each: the same id
	 * placed elsewhere is looked up again.
	 */
	private record Cached(ResourceKey<Level> dimension, BlockPos pos, List<SpeakerOutput> outputs, List<Integer> sizes) {}

	private PlayerOutputs() {
	}

	/** The loaded speakers of the media player {@code id} at {@code pos}, from the cache when it is still valid. */
	static List<SpeakerOutput> of(ServerLevel level, BlockPos pos, UUID id) {
		return cached(level, pos, id).outputs();
	}

	/** For each output of {@link #of}, in the same order, how many speakers touch in its group (1 when alone). */
	static List<Integer> groupSizes(ServerLevel level, BlockPos pos, UUID id) {
		return cached(level, pos, id).sizes();
	}

	private static Cached cached(ServerLevel level, BlockPos pos, UUID id) {
		Cached cached = CACHE.get(id);
		if (cached == null || !cached.dimension().equals(level.dimension()) || !cached.pos().equals(pos)) {
			List<SpeakerOutput> outputs = load(level, pos);
			cached = new Cached(level.dimension(), pos.immutable(), outputs, sizesOf(outputs));
			CACHE.put(id, cached);
		}
		return cached;
	}

	/** One group size per output; an output without a block counts as alone, and so does a duplicated position. */
	private static List<Integer> sizesOf(List<SpeakerOutput> outputs) {
		List<SpeakerPlace> places = new ArrayList<>();
		for (SpeakerOutput output : outputs) {
			output.block().ifPresent(block -> places.add(new SpeakerPlace(CableDevice.pos(block), output.kind())));
		}
		List<Integer> grouped = SpeakerGroups.sizes(places);
		List<Integer> sizes = new ArrayList<>();
		int next = 0;
		for (SpeakerOutput output : outputs) {
			Integer size = output.block().isPresent() ? grouped.get(next++) : null;
			sizes.add(size == null ? 1 : size);
		}
		return List.copyOf(sizes);
	}

	private static List<SpeakerOutput> load(ServerLevel level, BlockPos pos) {
		List<SpeakerOutput> outputs = new ArrayList<>();
		for (BlockPos speaker : CableNetwork.get(level).loadedSpeakers(pos)) {
			if (level.getBlockEntity(speaker) instanceof LinkedSpeakerBlockEntity linked) {
				outputs.add(new SpeakerOutput(Vec3.atCenterOf(speaker), Optional.of(speaker), linked.kind()));
			}
		}
		return List.copyOf(outputs);
	}

	/** The system of player {@code id} changed: its speakers are looked up again when next asked. */
	static void changed(UUID id) {
		CACHE.remove(id);
	}

	/** Forgets every player. */
	static void clear() {
		CACHE.clear();
	}
}
