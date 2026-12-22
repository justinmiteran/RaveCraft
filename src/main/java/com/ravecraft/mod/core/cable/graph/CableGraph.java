package com.ravecraft.mod.core.cable.graph;

import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.core.cable.device.SocketRef;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;

/**
 * The cables of one world and the devices they link. Every socket holds one cable at most, so a system is a single
 * line of devices with at most one media player somewhere along it. A device is known only while a cable holds it.
 * The state lives in a {@link CableStore}; {@link #systems()} reads the systems, {@link #clips()} works on clips,
 * {@link #loose()} on loose cables and {@link #moves()} moves devices; {@link SavedCables} rebuilds a saved graph.
 */
public final class CableGraph {
	private final CableStore store = new CableStore();
	private final CableSystems systems = new CableSystems(store);
	private final CableClips clips = new CableClips(this, store);
	private final ConnectRules rules = new ConnectRules(store, systems);
	private final DeviceMoves moves = new DeviceMoves(this, store);
	private final LooseCables loose = new LooseCables(this, store, rules);

	/**
	 * Lays a cable between two sockets, when the rules allow it.
	 *
	 * @param a one end
	 * @param b the other end
	 * @param color the colour of the cable, or {@link Segment#NO_COLOR}
	 * @param limits the server's limits
	 * @return {@link ConnectResult#CONNECTED}, or why nothing changed
	 */
	public ConnectResult connect(CableEnd a, CableEnd b, int color, CableLimits limits) {
		return connect(a, b, color, List.of(), limits);
	}

	/**
	 * Lays a cable held by clips between two sockets, when the rules allow it.
	 *
	 * @param a one end
	 * @param b the other end
	 * @param color the colour of the cable, or {@link Segment#NO_COLOR}
	 * @param clips the clips, ordered from {@code a} to {@code b}
	 * @param limits the server's limits
	 * @return {@link ConnectResult#CONNECTED}, or why nothing changed; {@link ConnectResult#TOO_FAR} when some span
	 *         is longer than the limit
	 */
	public ConnectResult connect(CableEnd a, CableEnd b, int color, List<Clip> clips, CableLimits limits) {
		ConnectResult result = rules.check(a, b, clips, limits);
		if (result == ConnectResult.CONNECTED) {
			store.putDevice(a.socket().pos(), a.device());
			store.putDevice(b.socket().pos(), b.device());
			store.plugSegment(new Segment(a.socket(), b.socket(), color, clips));
		}
		return result;
	}

	/**
	 * The clips of this graph.
	 *
	 * @return a live view of them
	 */
	public CableClips clips() {
		return clips;
	}

	/**
	 * The systems of this graph.
	 *
	 * @return a live view of them
	 */
	public CableSystems systems() {
		return systems;
	}

	/**
	 * The loose cables of this graph.
	 *
	 * @return a live view of them
	 */
	public LooseCables loose() {
		return loose;
	}

	/**
	 * The devices of this graph that leave or move.
	 *
	 * @return a live view of them
	 */
	public DeviceMoves moves() {
		return moves;
	}

	/**
	 * The state of this graph, for the helpers of this package that edit it.
	 *
	 * @return the store
	 */
	CableStore store() {
		return store;
	}

	/**
	 * Unplugs the cable of a socket.
	 *
	 * @param socket either end of the cable
	 * @return the cable that was there
	 */
	public Optional<Segment> disconnect(SocketRef socket) {
		Segment segment = store.segment(socket);
		if (segment == null) {
			return Optional.empty();
		}
		store.unplugSegment(segment);
		store.forgetAlone(segment.a().pos());
		store.forgetAlone(segment.b().pos());
		return Optional.of(segment);
	}

	/**
	 * The cable of a socket.
	 *
	 * @param socket the socket
	 * @return its cable, or nothing when it is free
	 */
	public Optional<Segment> at(SocketRef socket) {
		return Optional.ofNullable(store.segment(socket));
	}

	/**
	 * The cables of a device.
	 *
	 * @param pos the device
	 * @return its cables, socket 0 first
	 */
	public List<Segment> segments(DevicePos pos) {
		int sockets = device(pos).map(Device::plan).orElse(SocketPlan.SPEAKER).size();
		List<Segment> found = new ArrayList<>(sockets);
		for (int socket = 0; socket < sockets; socket++) {
			at(new SocketRef(pos, socket)).ifPresent(found::add);
		}
		return found;
	}

	/**
	 * The device at a place.
	 *
	 * @param pos the place
	 * @return the device, or nothing when no cable holds one there
	 */
	public Optional<Device> device(DevicePos pos) {
		return Optional.ofNullable(store.device(pos));
	}

	/**
	 * Remembers whether a media player is on.
	 *
	 * @param pos the media player
	 * @param powered whether it is on
	 * @return true when that changed something
	 */
	public boolean setPowered(DevicePos pos, boolean powered) {
		Device device = store.device(pos);
		if (device == null || device.powered() == powered) {
			return false;
		}
		store.putDevice(pos, device.withPowered(powered));
		return true;
	}

	/**
	 * The first free socket of a device.
	 *
	 * @param pos the device
	 * @return its first free socket, or nothing when all are taken
	 */
	public OptionalInt freeSocket(DevicePos pos) {
		Device device = store.device(pos);
		int sockets = (device == null ? SocketPlan.SPEAKER : device.plan()).size();
		return IntStream.range(0, sockets).filter(socket -> !store.taken(new SocketRef(pos, socket)))
				.filter(socket -> systems().pluggable(new SocketRef(pos, socket))).findFirst();
	}

	/**
	 * Adds a device that stays in the graph without cables: a mixer, whose table needs every block of the row.
	 *
	 * @param pos the device
	 * @param device the device
	 */
	public void place(DevicePos pos, Device device) {
		store.putDevice(pos, device);
	}

	/**
	 * Replaces a device of the graph by the same device with new settings.
	 *
	 * @param pos the device
	 * @param device what it is now
	 * @return true when that changed something
	 */
	public boolean update(DevicePos pos, Device device) {
		Device before = store.device(pos);
		if (before == null || before.equals(device)) {
			return false;
		}
		store.putDevice(pos, device);
		return true;
	}

	/**
	 * Every cable.
	 *
	 * @return each cable once
	 */
	public Collection<Segment> all() {
		return store.segments();
	}

	/**
	 * Every device a cable holds.
	 *
	 * @return a view of the devices by place
	 */
	public Map<DevicePos, Device> devices() {
		return store.devices();
	}
}
