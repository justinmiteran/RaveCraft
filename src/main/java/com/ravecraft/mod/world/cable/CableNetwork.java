package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.CableView;
import com.ravecraft.mod.config.AcousticConfig;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.CableDrop;
import com.ravecraft.mod.core.cable.CableEnd;
import com.ravecraft.mod.core.cable.CableGraph;
import com.ravecraft.mod.core.cable.CableLimits;
import com.ravecraft.mod.core.cable.CableUnclips;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.core.cable.ClipFace;
import com.ravecraft.mod.core.cable.ClipHit;
import com.ravecraft.mod.core.cable.ClipLoss;
import com.ravecraft.mod.core.cable.ConnectResult;
import com.ravecraft.mod.core.cable.Device;
import com.ravecraft.mod.core.cable.Cut;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.Lay;
import com.ravecraft.mod.core.cable.LooseCable;
import com.ravecraft.mod.core.cable.Removal;
import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.core.cable.SocketRef;
import com.ravecraft.mod.core.cable.SocketSpots;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The cables of one level, saved with it. What a change touches is updated once, at the end of the tick. */
public final class CableNetwork extends SavedData {
	private static final SavedDataType<CableNetwork> TYPE = new SavedDataType<>(RaveCraft.id("cables"),
			CableNetwork::new, CableCodecs.GRAPH.xmap(CableNetwork::new, CableNetwork::graph),
			DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
	private static final List<BiConsumer<ServerLevel, UUID>> LISTENERS = new CopyOnWriteArrayList<>();

	private final CableGraph graph;
	private final CableChanges changes = new CableChanges();
	/** The devices of each chunk, or null since the last change. */
	private @Nullable Map<ChunkPos, List<DevicePos>> byChunk;
	private @Nullable ServerLevel level;

	private CableNetwork() {
		this(new CableGraph());
	}

	private CableNetwork(CableGraph graph) {
		this.graph = graph;
	}

	/** Follows the devices as they load, unload and change. */
	public static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> get(level).flush(level));
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> get(level).chunkLoaded(chunk.getPos()));
		ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> get(level).chunkUnloaded(chunk.getPos()));
		ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register(CableNetwork::seen);
		ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register(CableNetwork::seen);
	}

	private static void seen(BlockEntity blockEntity, ServerLevel level) {
		if (blockEntity instanceof CableDevice device && device.device().isPresent()) {
			get(level).changes.mark(CableDevice.pos(blockEntity.getBlockPos()));
		}
	}

	/**
	 * The cables of a level.
	 *
	 * @param level the level
	 * @return its cables
	 */
	public static CableNetwork get(ServerLevel level) {
		CableNetwork network = level.getDataStorage().computeIfAbsent(TYPE);
		network.level = level;
		return network;
	}

	/**
	 * Tells the cables of a level that a block changed, when some clip is fixed to it. It costs one lookup when
	 * not, and nothing before the level has any cable.
	 *
	 * @param level the level
	 * @param pos the block that changed
	 */
	public static void blockChanged(ServerLevel level, BlockPos pos) {
		// World generation changes blocks on worker threads; chunks still being generated hold no clips.
		if (!level.getServer().isSameThread()) {
			return;
		}
		CableNetwork network = level.getDataStorage().get(TYPE);
		if (network != null && !network.graph.clips().hosts().isEmpty()) {
			network.level = level;
			network.blockChanged(pos);
		}
	}

	/**
	 * Tells the cables that a block changed: when a clip is fixed to it, its faces are judged at the end of the tick.
	 *
	 * @param pos the block that changed
	 */
	public void blockChanged(BlockPos pos) {
		DevicePos host = CableDevice.pos(pos);
		if (graph.clips().hosts().contains(host)) {
			changes.clipHost(host);
		}
	}

	/**
	 * Takes the clips out of a block whose faces no longer hold them. A cable whose spans still fit tightens and
	 * drops the clips; any other splits into loose cables hanging from the clips that remain, and what is left of it
	 * with no clip unplugs and drops, all at the block. See {@link CableGraph#loseClipsAt}.
	 */
	void clipLost(DevicePos host) {
		BlockPos pos = CableDevice.blockPos(host);
		BlockState state = level().getBlockState(pos);
		for (ClipLoss loss : graph.clips().loseAt(host,
				face -> !state.isFaceSturdy(level(), pos, Direction.valueOf(face.name())), limits())) {
			if (loss.dropped() > 0) {
				changes.drop(host, loss.color(), loss.dropped());
			}
			loss.ends().forEach(this::touched);
		}
	}

	/**
	 * Adds a listener called once per tick for each media player whose cables, speakers or power changed.
	 *
	 * @param listener told of the level and the speaker id of the player, when the player is loaded
	 */
	public static void onSystemChanged(BiConsumer<ServerLevel, UUID> listener) {
		LISTENERS.add(listener);
	}

	/**
	 * Lays a cable between two loaded devices, when the rules allow it.
	 *
	 * @param a one device
	 * @param socketA its socket
	 * @param b the other device
	 * @param socketB its socket
	 * @param color the colour of the cable, or {@link Segment#NO_COLOR}
	 * @return {@link ConnectResult#CONNECTED}, or why nothing changed
	 */
	public ConnectResult connect(BlockPos a, int socketA, BlockPos b, int socketB, int color) {
		return connect(a, socketA, b, socketB, color, List.of());
	}

	/**
	 * Lays a cable held by clips between two loaded devices, when the rules allow it.
	 *
	 * @param a one device
	 * @param socketA its socket
	 * @param b the other device
	 * @param socketB its socket
	 * @param color the colour of the cable, or {@link Segment#NO_COLOR}
	 * @param clips the clips, ordered from {@code a} to {@code b}
	 * @return {@link ConnectResult#CONNECTED}, or why nothing changed
	 */
	public ConnectResult connect(BlockPos a, int socketA, BlockPos b, int socketB, int color, List<Clip> clips) {
		Optional<CableEnd> from = end(a, socketA);
		Optional<CableEnd> to = end(b, socketB);
		if (from.isEmpty() || to.isEmpty()) {
			return ConnectResult.NO_FREE_SOCKET;
		}
		ConnectResult result = graph.connect(from.get(), to.get(), color, clips, limits());
		if (result == ConnectResult.CONNECTED) {
			touched(CableDevice.pos(a));
			touched(CableDevice.pos(b));
		}
		return result;
	}

	private static CableLimits limits() {
		return AcousticConfig.get().cables();
	}

	private Optional<CableEnd> end(BlockPos pos, int socket) {
		return CableChanges.device(level(), pos)
				.map(device -> new CableEnd(new SocketRef(CableDevice.pos(pos), socket), device));
	}

	private ServerLevel level() {
		return Objects.requireNonNull(level, "level");
	}

	/** Saves the graph and updates the device at {@code pos} at the end of the tick. */
	private void touched(DevicePos pos) {
		byChunk = null;
		setDirty();
		changes.resend(pos);
	}

	/**
	 * Leaves a cable plugged at a loaded device, hanging from its last clip.
	 *
	 * @param device the device
	 * @param socket its socket
	 * @param color the colour of the cable, or {@link Segment#NO_COLOR}
	 * @param clips the clips, ordered from the socket, the last one being the free end
	 * @return {@link ConnectResult#CONNECTED}, or why nothing changed
	 */
	public ConnectResult leave(BlockPos device, int socket, int color, List<Clip> clips) {
		Optional<CableEnd> start = end(device, socket);
		if (start.isEmpty()) {
			return ConnectResult.NO_FREE_SOCKET;
		}
		ConnectResult result = graph.loose().leave(start.get(), color, clips, limits());
		if (result == ConnectResult.CONNECTED) {
			touched(CableDevice.pos(device));
		}
		return result;
	}

	/**
	 * Takes a loose cable out of the world, to lay it on.
	 *
	 * @param socket the socket it is plugged into
	 * @return the cable that was there
	 */
	public Optional<LooseCable> resume(SocketRef socket) {
		Optional<LooseCable> resumed = graph.loose().resume(socket);
		resumed.ifPresent(cable -> touched(socket.pos()));
		return resumed;
	}

	/**
	 * Takes a cable at a clip. See {@link CableGraph#pick}.
	 *
	 * @param hit the clip, from {@link #clipAt}
	 * @return what goes to the hand, what stays and the refund; nothing when that cable is no longer there
	 */
	public Optional<Cut> pick(ClipHit hit) {
		Optional<Segment> laid = hit.loose() ? Optional.empty() : graph.at(hit.owner());
		Cut cut;
		try {
			cut = graph.clips().pick(hit);
		} catch (IllegalArgumentException gone) {
			return Optional.empty();
		}
		touched(hit.owner().pos());
		laid.ifPresent(this::touchedEnds);
		touched(cut.hand().start().pos());
		cut.left().ifPresent(cable -> touched(cable.socket().pos()));
		return Optional.of(cut);
	}

	/**
	 * Welds a cable in hand onto a loose end. See {@link CableGraph#join}.
	 *
	 * @param start the loaded device the lay is plugged into
	 * @param socket its socket, which must be the start of {@code lay}
	 * @param lay the cable in hand
	 * @param looseSocket the socket of the loose cable aimed at
	 * @return {@link ConnectResult#CONNECTED}, or why nothing changed
	 * @throws IllegalArgumentException when the start is not the start of the lay
	 */
	public ConnectResult join(BlockPos start, int socket, Lay lay, SocketRef looseSocket) {
		Optional<CableEnd> from = end(start, socket);
		if (from.isEmpty()) {
			return ConnectResult.NO_FREE_SOCKET;
		}
		ConnectResult result = graph.loose().join(from.get(), lay, looseSocket, limits());
		if (result == ConnectResult.CONNECTED) {
			touched(CableDevice.pos(start));
			touched(looseSocket.pos());
		}
		return result;
	}

	/**
	 * The clip a player aims at, on a cable between two sockets or a loose one.
	 *
	 * @param host the block aimed at
	 * @param face the face aimed at
	 * @param hit the aimed point
	 * @return the nearest clip of that face within {@link ClipHit#REACH}, if any
	 */
	public Optional<ClipHit> clipAt(BlockPos host, Direction face, Vec3 hit) {
		return graph.clips().at(CableDevice.pos(host), ClipFace.valueOf(face.name()), new Vec(hit.x, hit.y, hit.z),
				ClipHit.REACH);
	}

	/**
	 * Unplugs the cable of a socket, without dropping it.
	 *
	 * @param pos the device
	 * @param socket its socket
	 * @return the cable that was there
	 */
	public Optional<Segment> unplug(BlockPos pos, int socket) {
		Optional<Segment> unplugged = graph.disconnect(new SocketRef(CableDevice.pos(pos), socket));
		unplugged.ifPresent(this::touchedEnds);
		return unplugged;
	}

	/**
	 * Takes clips off a cable with an empty hand. See {@link CableUnclips}.
	 *
	 * @param hit the clip, from {@link #clipAt}
	 * @param whole whether the whole cable comes off, or only that clip
	 * @return what became of the cable, with the items to give back; nothing when it is no longer there
	 */
	public Optional<ClipLoss> unclip(ClipHit hit, boolean whole) {
		Optional<ClipLoss> loss = whole ? CableUnclips.whole(graph, hit) : CableUnclips.one(graph, hit, limits());
		loss.ifPresent(lost -> lost.ends().forEach(this::touched));
		return loss;
	}

	private void touchedEnds(Segment segment) {
		touched(segment.a().pos());
		touched(segment.b().pos());
	}

	/**
	 * Takes a device that left the world out of the graph. Each of its cables held by clips stays loose at the other
	 * device, hanging from the clip nearest the broken one; the others drop at its place.
	 *
	 * @param pos where it was
	 */
	public void removed(BlockPos pos) {
		removed(CableDevice.pos(pos));
	}

	/** Takes the device at {@code pos} out of the graph: its cables with clips stay loose, the others drop. */
	void removed(DevicePos pos) {
		List<Segment> held = graph.segments(pos);
		Removal removal = graph.moves().remove(pos);
		for (CableDrop drop : removal.drops()) {
			changes.drop(pos, drop.color(), drop.count());
		}
		touched(pos);
		held.forEach(this::touchedEnds);
		removal.left().forEach(cable -> touched(cable.socket().pos()));
	}

	/**
	 * Whether a device may move with its cables.
	 *
	 * @param from where the device is
	 * @param to where it would go
	 * @return false when a cable would be too long
	 */
	public boolean canMove(BlockPos from, BlockPos to) {
		return graph.moves().canMove(CableDevice.pos(from), CableDevice.pos(to), limits());
	}

	/**
	 * Moves a device with its cables, when none of them would be too long.
	 *
	 * @param from where the device is
	 * @param to where it goes
	 * @return false when a cable refuses, and nothing changed
	 */
	public boolean move(BlockPos from, BlockPos to) {
		if (!canMove(from, to)) {
			return false;
		}
		DevicePos source = CableDevice.pos(from);
		DevicePos target = CableDevice.pos(to);
		graph.moves().move(source, target);
		graph.segments(target).forEach(this::touchedEnds);
		touched(target);
		touched(source);
		return true;
	}

	/**
	 * Remembers whether a media player is on.
	 *
	 * @param pos the media player
	 * @param on whether it is on
	 */
	public void powered(BlockPos pos, boolean on) {
		powered(CableDevice.pos(pos), on);
	}

	/** Remembers whether the media player at {@code pos} is on. */
	void powered(DevicePos pos, boolean on) {
		if (graph.setPowered(pos, on)) {
			setDirty();
			changes.mark(pos);
		}
	}

	/**
	 * The speakers of a media player that are loaded.
	 *
	 * @param player the media player
	 * @return its loaded speakers: those of output 0, then those of output 1, nearest first
	 */
	public List<BlockPos> loadedSpeakers(BlockPos player) {
		return graph.systems().speakers(CableDevice.pos(player)).stream().map(CableDevice::blockPos)
				.filter(pos -> CableChanges.device(level(), pos).isPresent()).toList();
	}

	/**
	 * The cables of a device, as clients see them.
	 *
	 * @param pos the device
	 * @return its cables, socket 0 first
	 */
	public List<CableView> views(BlockPos pos) {
		DevicePos device = CableDevice.pos(pos);
		List<CableView> views = new ArrayList<>();
		for (int socket = 0; socket <= 1; socket++) {
			SocketRef near = new SocketRef(device, socket);
			graph.at(near).map(segment -> view(near, segment)).ifPresent(views::add);
			graph.loose().at(near).map(this::view).ifPresent(views::add);
		}
		return views;
	}

	/** A loose cable seen from its device: it runs through all its clips to the spot of the last one. */
	private CableView view(LooseCable cable) {
		SocketRef near = cable.socket();
		return new CableView(near.socket(), near.pos(), spot(near), cable.end().spot(), cable.color(), true,
				cable.clips(), true);
	}

	/** {@code segment} seen from its end {@code near}. The lowest device draws it. */
	private CableView view(SocketRef near, Segment segment) {
		SocketRef far = segment.other(near);
		return new CableView(near.socket(), far.pos(), spot(near), spot(far), segment.color(),
				near.pos().compareTo(far.pos()) < 0, segment.clipsFrom(near), false);
	}

	private Vec spot(SocketRef socket) {
		Device device = graph.device(socket.pos()).orElseThrow();
		return SocketSpots.of(device, socket.pos(), socket.socket());
	}

	/**
	 * The graph itself.
	 *
	 * @return the cables and the devices they link
	 */
	public CableGraph graph() {
		return graph;
	}

	/**
	 * Checks the devices of a chunk that just loaded: those whose block is gone leave the graph.
	 *
	 * @param chunk the chunk
	 */
	public void chunkLoaded(ChunkPos chunk) {
		devicesIn(chunk).forEach(changes::mark);
	}

	/**
	 * Saves the cables, when they changed, as a chunk holding devices unloads: its blocks are saved now, and the
	 * cables must not lag behind them if the server is then stopped without saving.
	 *
	 * @param chunk the chunk
	 */
	public void chunkUnloaded(ChunkPos chunk) {
		if (isDirty() && !devicesIn(chunk).isEmpty()) {
			level().getDataStorage().scheduleSave();
		}
	}

	/** The devices of {@code chunk}, from an index made again after each change. */
	private List<DevicePos> devicesIn(ChunkPos chunk) {
		if (byChunk == null) {
			Map<ChunkPos, List<DevicePos>> index = new HashMap<>();
			for (DevicePos pos : graph.devices().keySet()) {
				index.computeIfAbsent(ChunkPos.containing(CableDevice.blockPos(pos)), c -> new ArrayList<>()).add(pos);
			}
			byChunk = index;
		}
		return byChunk.getOrDefault(chunk, List.of());
	}

	private void flush(ServerLevel level) {
		changes.flush(this, level, id -> LISTENERS.forEach(listener -> listener.accept(level, id)));
	}
}
