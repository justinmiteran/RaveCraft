package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.core.cable.CableGraph;
import com.ravecraft.mod.core.cable.Device;
import com.ravecraft.mod.core.cable.DevicePos;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

/** What changed in the cables of a level since the last tick, and what follows from it. */
final class CableChanges {
	private static final List<BiConsumer<ServerLevel, Collection<DevicePos>>> TOUCHED = new CopyOnWriteArrayList<>();

	private final Set<DevicePos> marked = new LinkedHashSet<>();
	private final Set<DevicePos> clipHosts = new LinkedHashSet<>();
	private final Set<DevicePos> resent = new LinkedHashSet<>();
	private final List<Drop> drops = new ArrayList<>();

	/** Cables to drop where a device was. */
	private record Drop(DevicePos pos, int color, int count) {
	}

	/**
	 * Adds a listener told, once per tick and level, of the devices whose cables changed or were checked.
	 *
	 * @param listener told of the level and those devices, never an empty collection
	 */
	static void onTouched(BiConsumer<ServerLevel, Collection<DevicePos>> listener) {
		TOUCHED.add(listener);
	}

	/** Checks the device at {@code pos} and its system. */
	void mark(DevicePos pos) {
		marked.add(pos);
	}

	/** Like {@link #mark}, and sends its cables to the clients. */
	void resend(DevicePos pos) {
		marked.add(pos);
		resent.add(pos);
	}

	/** Judges again, at the end of the tick, the clips fixed to the block at {@code pos}. */
	void clipHost(DevicePos pos) {
		clipHosts.add(pos);
	}

	/** Drops {@code count} cables where a device was. */
	void drop(DevicePos pos, int color, int count) {
		drops.add(new Drop(pos, color, count));
	}

	/** Applies everything that changed, and tells {@code listener} the players whose system did. */
	void flush(CableNetwork network, ServerLevel level, Consumer<UUID> listener) {
		if (marked.isEmpty() && clipHosts.isEmpty()) {
			return;
		}
		List<DevicePos> hosts = List.copyOf(clipHosts);
		clipHosts.clear();
		hosts.forEach(network::clipLost);
		List.copyOf(marked).forEach(pos -> check(network, level, pos));
		drops.forEach(drop -> CableDrops.spawn(level, CableDevice.blockPos(drop.pos), drop.color, drop.count));
		drops.clear();
		List<DevicePos> touched = List.copyOf(marked);
		List<DevicePos> sent = List.copyOf(resent);
		marked.clear();
		resent.clear();
		refresh(network.graph(), level, touched, listener);
		sent.forEach(pos -> send(level, CableDevice.blockPos(pos)));
		if (!touched.isEmpty()) {
			TOUCHED.forEach(each -> each.accept(level, touched));
		}
	}

	/** A device whose block is gone leaves the graph; a media player tells whether it is on. */
	private static void check(CableNetwork network, ServerLevel level, DevicePos pos) {
		Optional<Device> known = network.graph().device(pos);
		BlockPos block = CableDevice.blockPos(pos);
		LevelChunk chunk = chunk(level, block);
		if (known.isEmpty() || chunk == null) {
			return;
		}
		if (!CableDevice.matches(chunk.getBlockState(block), known.get())) {
			network.removed(pos);
		} else {
			device(level, block).ifPresent(device -> network.powered(pos, device.powered()));
		}
	}

	/** Lights the speakers of each system {@code touched} belongs to, and tells its player. */
	private static void refresh(CableGraph graph, ServerLevel level, List<DevicePos> touched, Consumer<UUID> listener) {
		Set<DevicePos> done = new HashSet<>();
		for (DevicePos pos : touched) {
			if (!done.contains(pos)) {
				Set<DevicePos> system = graph.systems().system(pos);
				done.addAll(system);
				refreshSystem(graph, level, system, listener);
			}
		}
	}

	private static void refreshSystem(CableGraph graph, ServerLevel level, Set<DevicePos> system,
			Consumer<UUID> listener) {
		DevicePos any = system.iterator().next();
		boolean on = graph.systems().playerOf(any).flatMap(graph::device).filter(Device::powered).isPresent();
		for (DevicePos pos : system) {
			BlockPos block = CableDevice.blockPos(pos);
			light(level, block, on);
			if (blockEntity(level, block) instanceof SpeakerBlockEntity player && player.kind().isEmpty()) {
				listener.accept(player.data().id());
			}
		}
	}

	private static void light(ServerLevel level, BlockPos pos, boolean on) {
		LevelChunk chunk = chunk(level, pos);
		if (chunk == null) {
			return;
		}
		BlockState state = chunk.getBlockState(pos);
		if (state.getBlock() instanceof LinkedSpeakerBlock && state.getValue(LinkedSpeakerBlock.LIT) != on) {
			level.setBlock(pos, state.setValue(LinkedSpeakerBlock.LIT, on), Block.UPDATE_CLIENTS);
		}
	}

	private static void send(ServerLevel level, BlockPos pos) {
		if (blockEntity(level, pos) instanceof CableDevice) {
			BlockState state = level.getBlockState(pos);
			level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
		}
	}

	/** Whether the chunk of {@code pos} is loaded, without loading it. */
	static boolean loaded(ServerLevel level, BlockPos pos) {
		return chunk(level, pos) != null;
	}

	/** The device at {@code pos}, when it is loaded. */
	static Optional<Device> device(ServerLevel level, BlockPos pos) {
		return blockEntity(level, pos) instanceof CableDevice device ? device.device() : Optional.empty();
	}

	private static @Nullable BlockEntity blockEntity(ServerLevel level, BlockPos pos) {
		LevelChunk chunk = chunk(level, pos);
		return chunk == null ? null : chunk.getBlockEntity(pos);
	}

	private static @Nullable LevelChunk chunk(ServerLevel level, BlockPos pos) {
		return level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()),
				SectionPos.blockToSectionCoord(pos.getZ()));
	}
}
