package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.Lay;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.CableLimits;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.core.cable.signal.Fed;
import com.ravecraft.mod.core.cable.signal.Signals;
import com.ravecraft.mod.world.ServerParts;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/** The cables of one level, saved with it. What a change touches is updated once, at the end of the tick. */
public final class CableNetwork extends SavedData {
	private static final SavedDataType<CableNetwork> TYPE = new SavedDataType<>(RaveCraft.id("cables"),
			CableNetwork::new, CableGraphCodec.GRAPH.xmap(CableNetwork::new, CableNetwork::graph),
			DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final CableGraph graph;
	private final CableChanges changes = new CableChanges();
	private final CableChunks chunks;
	private final CableDevices devices = new CableDevices(this);
	private final AimedClips aimedClips = new AimedClips(this);
	private @Nullable ServerLevel level;

	private CableNetwork() {
		this(new CableGraph());
	}

	private CableNetwork(CableGraph graph) {
		this.graph = graph;
		this.chunks = new CableChunks(this);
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
			network.devices.blockChanged(pos);
		}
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

	/** The cable limits set for this server. */
	CableLimits limits() {
		return ServerParts.of(level().getServer()).acoustics().get().cables();
	}

	private Optional<CableEnd> end(BlockPos pos, int socket) {
		return CableChanges.device(level(), pos)
				.map(device -> new CableEnd(new SocketRef(CableDevice.pos(pos), socket), device));
	}

	/** The level these cables belong to. */
	ServerLevel level() {
		return Objects.requireNonNull(level, "level");
	}

	/** Saves the graph and updates the device at {@code pos} at the end of the tick. */
	void touched(DevicePos pos) {
		chunks.invalidate();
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

	/** Saves the graph and updates both ends of {@code segment} at the end of the tick. */
	void touchedEnds(Segment segment) {
		touched(segment.a().pos());
		touched(segment.b().pos());
	}

	/**
	 * The speakers of a media player that are loaded.
	 *
	 * @param player the media player
	 * @return its loaded speakers: those of output 0, then those of output 1, nearest first
	 */
	public List<SocketSpeaker> loadedSpeakers(BlockPos player) {
		List<SocketSpeaker> loaded = new ArrayList<>();
		DevicePos playerPos = CableDevice.pos(player);
		var drives = AmpPower.drives(this, level(), playerPos);
		var signals = new Signals(graph);
		var paths = signals.paths(playerPos);
		for (Fed fed : signals.flow(playerPos).fed()) {
			BlockPos pos = CableDevice.blockPos(fed.pos());
			if (CableChanges.device(level(), pos).isPresent()) {
				loaded.add(new SocketSpeaker(pos, fed.output(), fed.gainDb(),
						drives.applyAsDouble(fed.source()), paths.getOrDefault(fed.pos(), List.of())));
			}
		}
		return List.copyOf(loaded);
	}

	/**
	 * The life of the devices: blocks that change under clips, devices that go, move or are switched on.
	 *
	 * @return the devices of these cables
	 */
	public CableDevices devices() {
		return devices;
	}

	/**
	 * The devices of these cables by chunk, checked as chunks load and unload.
	 *
	 * @return the chunk index
	 */
	public CableChunks chunks() {
		return chunks;
	}

	/**
	 * The clips players aim at: finding the one aimed, taking a cable or clips off there.
	 *
	 * @return the aimed clips of these cables
	 */
	public AimedClips aimedClips() {
		return aimedClips;
	}

	/** What changed since the last flush. */
	CableChanges changes() {
		return changes;
	}

	/**
	 * The graph itself.
	 *
	 * @return the cables and the devices they link
	 */
	public CableGraph graph() {
		return graph;
	}
}
