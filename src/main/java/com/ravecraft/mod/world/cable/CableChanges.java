package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.signal.Flow;
import com.ravecraft.mod.core.cable.signal.Signals;
import com.ravecraft.mod.core.cable.signal.SplitterLeds;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

/** What changed in the cables of a level since the last tick, and what follows from it. */
final class CableChanges {
	private final Set<DevicePos> marked = new LinkedHashSet<>();
	private final Set<DevicePos> clipHosts = new LinkedHashSet<>();
	private final Set<DevicePos> resent = new LinkedHashSet<>();
	private final List<Drop> drops = new ArrayList<>();

	/** Cables to drop where a device was. */
	private record Drop(DevicePos pos, int color, int count) {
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
		hosts.forEach(network.devices()::clipLost);
		List.copyOf(marked).forEach(pos -> check(network, level, pos));
		drops.forEach(drop -> CableDrops.spawn(level, CableDevice.blockPos(drop.pos), drop.color, drop.count));
		drops.clear();
		List<DevicePos> touched = List.copyOf(marked);
		List<DevicePos> sent = List.copyOf(resent);
		marked.clear();
		resent.clear();
		refresh(network, level, touched, listener);
		sent.forEach(pos -> send(level, CableDevice.blockPos(pos)));
		if (!touched.isEmpty()) {
			CableDevicesTouched.EVENT.invoker().touched(level, touched);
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
			network.devices().removed(pos);
		} else {
			device(level, block).ifPresent(device -> loaded(network, pos, block, device));
		}
	}

	/**
	 * Takes what a loaded device says it is: whether a media player is on, the settings and trips of an amplifier, which
	 * the saved graph does not keep, the settings of a processor, which its block saves last.
	 */
	private static void loaded(CableNetwork network, DevicePos pos, BlockPos block, Device device) {
		if (device instanceof Device.Amplifier || device instanceof Device.Processor) {
			network.devices().updated(block, device);
		} else {
			network.devices().powered(pos, device.powered());
		}
	}

	/** Lights the speakers of each system {@code touched} belongs to, and tells its player. */
	private static void refresh(CableNetwork network, ServerLevel level, List<DevicePos> touched,
			Consumer<UUID> listener) {
		CableGraph graph = network.graph();
		Set<DevicePos> done = new HashSet<>();
		for (DevicePos pos : touched) {
			if (!done.contains(pos)) {
				Set<DevicePos> system = graph.systems().system(pos);
				done.addAll(system);
				refreshSystem(network, level, system, listener);
			}
		}
	}

	/**
	 * What lights up in a system: its powered players, the speakers they feed, the amp inputs that get a playing
	 * signal, and where that signal goes, for the splitters.
	 */
	private record Lights(Set<DevicePos> players, Set<DevicePos> fed, CableGraph graph, Flow playing) {
		static Lights of(CableNetwork network, Set<DevicePos> system) {
			CableGraph graph = network.graph();
			List<DevicePos> players = graph.systems().players(system.iterator().next()).stream()
					.filter(pos -> graph.device(pos).filter(Device::powered).isPresent()).toList();
			Flow flow = Flow.merge(players.stream().map(new Signals(graph)::flow).toList());
			Flow playing = Flow.merge(players.stream().filter(network.devices()::isPlaying)
					.map(new Signals(graph)::flow).toList());
			return new Lights(Set.copyOf(players), Set.copyOf(flow.speakers()), graph, playing);
		}

		/** Whether each of the first {@code sockets} sockets of the device at {@code pos} gets a playing signal. */
		boolean[] signal(DevicePos pos, int sockets) {
			boolean[] signal = new boolean[sockets];
			for (int socket = 0; socket < sockets; socket++) {
				signal[socket] = playing.ampInputs().containsKey(new SocketRef(pos, socket));
			}
			return signal;
		}

		boolean lit(DevicePos pos) {
			return players.contains(pos) || fed.contains(pos);
		}

		SplitterLeds splitter(DevicePos pos) {
			return SplitterLeds.of(graph, playing, pos);
		}
	}

	private static void refreshSystem(CableNetwork network, ServerLevel level, Set<DevicePos> system,
			Consumer<UUID> listener) {
		Lights lights = Lights.of(network, system);
		AmpPower.apply(level, system, AmpPower.loads(network, level, system.iterator().next()));
		for (DevicePos pos : system) {
			BlockPos block = CableDevice.blockPos(pos);
			light(level, block, pos, lights);
			if (blockEntity(level, block) instanceof CableDevice device) {
				device.playerId().ifPresent(listener);
			}
		}
	}

	/** Sets the light of the speaker, or the LEDs of the amp or splitter, at {@code block} to what {@code lights} and its loads say. */
	private static void light(ServerLevel level, BlockPos block, DevicePos pos, Lights lights) {
		LevelChunk chunk = chunk(level, block);
		if (chunk == null) {
			return;
		}
		BlockState state = chunk.getBlockState(block);
		BlockState lit = state;
		if (state.getBlock() instanceof DeviceBlock && state.hasProperty(BlockStateProperties.LIT)) {
			lit = state.setValue(BlockStateProperties.LIT, lights.lit(pos));
		} else if (chunk.getBlockEntity(block) instanceof PlacedAmplifier amp) {
			// an input and an output per channel
			lit = amp.showingLeds(state, lights.signal(pos, 2 * amp.channels()));
		} else if (chunk.getBlockEntity(block) instanceof PlacedSplitter splitter) {
			lit = splitter.showingLeds(state, lights.splitter(pos));
		}
		if (lit != state) {
			level.setBlock(block, lit, Block.UPDATE_CLIENTS);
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

	/** The block entity at {@code pos}, when its chunk is loaded. */
	static @Nullable BlockEntity blockEntity(ServerLevel level, BlockPos pos) {
		LevelChunk chunk = chunk(level, pos);
		return chunk == null ? null : chunk.getBlockEntity(pos);
	}

	private static @Nullable LevelChunk chunk(ServerLevel level, BlockPos pos) {
		return level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()),
				SectionPos.blockToSectionCoord(pos.getZ()));
	}
}
