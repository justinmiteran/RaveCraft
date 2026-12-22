package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.LinkedSpeakerBlockEntity;
import com.ravecraft.mod.core.acoustics.radiation.SpeakerGroups;
import com.ravecraft.mod.core.cable.signal.RoutedPath;
import com.ravecraft.mod.core.cable.signal.SpeakerPlace;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.world.cable.CableNetwork;
import com.ravecraft.mod.world.cable.SocketSpeaker;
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
	private final Map<UUID, Cached> cachedOutputs = new HashMap<>();

	/**
	 * The outputs of the player at {@code pos} in {@code dimension}, with the size of the group of each: the same id
	 * placed elsewhere is looked up again.
	 */
	private record Cached(ResourceKey<Level> dimension, BlockPos pos, ChannelLayout layout, List<SpeakerOutput> outputs,
			List<Integer> sizes) {}

	PlayerOutputs() {
	}

	/** The loaded speakers of the media player {@code id} at {@code pos}, from the cache when it is still valid. */
	List<SpeakerOutput> loaded(ServerLevel level, BlockPos pos, UUID id, ChannelLayout layout) {
		return cached(level, pos, id, layout).outputs();
	}

	/** For each output of {@link #loaded}, in the same order, how many speakers touch in its group (1 when alone). */
	List<Integer> groupSizes(ServerLevel level, BlockPos pos, UUID id, ChannelLayout layout) {
		return cached(level, pos, id, layout).sizes();
	}

	private Cached cached(ServerLevel level, BlockPos pos, UUID id, ChannelLayout layout) {
		Cached cached = cachedOutputs.get(id);
		if (cached == null || !cached.dimension().equals(level.dimension()) || !cached.pos().equals(pos)
				|| cached.layout() != layout) {
			List<SpeakerOutput> outputs = load(level, pos, layout);
			cached = new Cached(level.dimension(), pos.immutable(), layout, outputs, sizesOf(outputs));
			cachedOutputs.put(id, cached);
		}
		return cached;
	}

	/** One group size per output; an output without a block counts as alone, and so does a duplicated position. */
	private List<Integer> sizesOf(List<SpeakerOutput> outputs) {
		List<SpeakerPlace> places = new ArrayList<>();
		for (SpeakerOutput output : outputs) {
			output.block().ifPresent(block -> places.add(new SpeakerPlace(CableDevice.pos(block), output.kind(), output.channel(),
					output.gainDb(), output.drive(), output.paths())));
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

	/** The audible speakers of player {@code pos}, each with its paths through mixer tables routed to its channel. */
	private List<SpeakerOutput> load(ServerLevel level, BlockPos pos, ChannelLayout layout) {
		List<SpeakerOutput> outputs = new ArrayList<>();
		for (SocketSpeaker placed : CableNetwork.get(level).loadedSpeakers(pos)) {
			boolean audible = placed.gainDb() != Double.NEGATIVE_INFINITY;
			if (audible && level.getBlockEntity(placed.pos()) instanceof LinkedSpeakerBlockEntity linked) {
				OutputChannel channel = OutputChannel.of(layout, placed.socket(), linked.kind());
				List<RoutedPath> paths = placed.paths().stream().map(path -> path.route(layout, linked.kind())).toList();
				outputs.add(new SpeakerOutput(centre(linked), Optional.of(placed.pos()), linked.kind(), channel,
						placed.gainDb(), placed.drive(), paths));
			}
		}
		return List.copyOf(outputs);
	}

	private static Vec3 centre(LinkedSpeakerBlockEntity speaker) {
		return speaker.getBlockState().getBlock() instanceof LinkedSpeakerBlock block
				? block.soundCentre(speaker.getBlockPos()) : Vec3.atCenterOf(speaker.getBlockPos());
	}

	/** The system of player {@code id} changed: its speakers are looked up again when next asked. */
	void changed(UUID id) {
		cachedOutputs.remove(id);
	}
}
