package com.ravecraft.mod.core.cable.graph;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.device.SocketSpots;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * What a {@link CableGraph} holds: the devices, the cable of each socket, the loose cables and how many clips each
 * block holds. It keeps them consistent with one another and checks no rule: {@link CableGraph} and its helpers do.
 */
final class CableStore {
	private final Map<DevicePos, Device> devices = new TreeMap<>();
	private final Map<SocketRef, Segment> sockets = new TreeMap<>();
	private final Map<SocketRef, LooseCable> loose = new TreeMap<>();
	/** How many clips each block holds, for the blocks that hold some. */
	private final Map<DevicePos, Integer> clipCounts = new TreeMap<>();

	/**
	 * The device at a place.
	 *
	 * @param pos the place
	 * @return the device, or null when no cable holds one there
	 */
	Device device(DevicePos pos) {
		return devices.get(pos);
	}

	/**
	 * Remembers the device at a place, replacing the one there.
	 *
	 * @param pos the place
	 * @param device the device
	 */
	void putDevice(DevicePos pos, Device device) {
		devices.put(pos, device);
	}

	/**
	 * Forgets the device at a place.
	 *
	 * @param pos the place
	 */
	void removeDevice(DevicePos pos) {
		devices.remove(pos);
	}

	/**
	 * Every device a cable holds.
	 *
	 * @return a view of the devices by place
	 */
	Map<DevicePos, Device> devices() {
		return Collections.unmodifiableMap(devices);
	}

	/**
	 * The cable of a socket.
	 *
	 * @param socket the socket
	 * @return its cable, or null when it is free
	 */
	Segment segment(SocketRef socket) {
		return sockets.get(socket);
	}

	/**
	 * Every cable.
	 *
	 * @return each cable once
	 */
	Collection<Segment> segments() {
		return new LinkedHashSet<>(sockets.values());
	}

	/**
	 * The loose cable plugged at a socket.
	 *
	 * @param socket the socket
	 * @return its loose cable, or null
	 */
	LooseCable loose(SocketRef socket) {
		return loose.get(socket);
	}

	/**
	 * Every loose cable.
	 *
	 * @return a view of them, in socket order
	 */
	Collection<LooseCable> allLoose() {
		return Collections.unmodifiableCollection(loose.values());
	}

	/**
	 * Whether a cable, laid or loose, is plugged at a socket.
	 *
	 * @param socket the socket
	 * @return true when it is taken
	 */
	boolean taken(SocketRef socket) {
		return sockets.containsKey(socket) || loose.containsKey(socket);
	}

	/**
	 * The blocks that hold at least one clip.
	 *
	 * @return a live view, kept up to date as cables are laid and unplugged
	 */
	Set<DevicePos> clipHosts() {
		return Collections.unmodifiableSet(clipCounts.keySet());
	}

	/**
	 * Plugs a loose cable at its socket and counts its clips.
	 *
	 * @param cable the cable
	 */
	void plugLoose(LooseCable cable) {
		loose.put(cable.socket(), cable);
		cable.clips().forEach(clip -> clipCounts.merge(clip.host(), 1, Integer::sum));
	}

	/**
	 * Unplugs a loose cable and forgets its clips.
	 *
	 * @param cable the cable
	 */
	void unplugLoose(LooseCable cable) {
		loose.remove(cable.socket());
		cable.clips().forEach(clip -> clipCounts.computeIfPresent(clip.host(), (host, n) -> n > 1 ? n - 1 : null));
	}

	/**
	 * Plugs a cable at both its sockets and counts its clips.
	 *
	 * @param segment the cable
	 */
	void plugSegment(Segment segment) {
		sockets.put(segment.a(), segment);
		sockets.put(segment.b(), segment);
		segment.clips().forEach(clip -> clipCounts.merge(clip.host(), 1, Integer::sum));
	}

	/**
	 * Unplugs a cable from both its sockets and forgets its clips.
	 *
	 * @param segment the cable
	 */
	void unplugSegment(Segment segment) {
		sockets.remove(segment.a());
		sockets.remove(segment.b());
		segment.clips().forEach(clip -> clipCounts.computeIfPresent(clip.host(), (host, n) -> n > 1 ? n - 1 : null));
	}

	/**
	 * Forgets a device no cable holds any more. A mixer stays: its table needs every block of the row.
	 *
	 * @param pos the device
	 */
	void forgetAlone(DevicePos pos) {
		Device device = devices.get(pos);
		if (device == null || device.isMixer()) {
			return;
		}
		for (int socket = 0; socket < device.plan().size(); socket++) {
			if (taken(new SocketRef(pos, socket))) {
				return;
			}
		}
		devices.remove(pos);
	}

	/**
	 * Where a socket is, in the world.
	 *
	 * @param socket a socket of a known device
	 * @return its spot
	 */
	Vec spot(SocketRef socket) {
		return SocketSpots.of(devices.get(socket.pos()), socket.pos(), socket.socket());
	}
}
