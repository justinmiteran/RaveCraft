package com.ravecraft.mod.core.cable.graph;

import com.ravecraft.mod.core.cable.device.Direction;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.cable.clip.CableSpans;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketSpots;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Whether a cable may be laid between two sockets: its spans must fit, both sockets must be free, it must not join
 * two outputs or two inputs, and the two systems must be able to become one (not the same device, one media player at most unless a mixer joins them, and no
 * more speakers than the limit).
 */
final class ConnectRules {
	private final CableStore store;
	private final CableSystems systems;

	/**
	 * Rules over the cables of {@code store}.
	 *
	 * @param store the graph's cables
	 * @param systems the systems they form
	 */
	ConnectRules(CableStore store, CableSystems systems) {
		this.store = store;
		this.systems = systems;
	}

	/**
	 * Why a cable may not be laid between {@code a} and {@code b}, or {@link ConnectResult#CONNECTED}.
	 *
	 * @param a one end
	 * @param b the other end
	 * @param clips the clips, ordered from {@code a} to {@code b}
	 * @param limits the server's limits
	 * @return the verdict
	 */
	ConnectResult check(CableEnd a, CableEnd b, List<Clip> clips, CableLimits limits) {
		Vec from = SocketSpots.of(a.device(), a.socket().pos(), a.socket().socket());
		Vec to = SocketSpots.of(b.device(), b.socket().pos(), b.socket().socket());
		if (!CableSpans.fits(CableSpans.points(from, clips, to), limits.maxLength())) {
			return ConnectResult.TOO_FAR;
		}
		if (store.taken(a.socket()) || store.taken(b.socket())) {
			return ConnectResult.NO_FREE_SOCKET;
		}
		Direction way = direction(a);
		if (way != Direction.THROUGH && way == direction(b)) {
			return way == Direction.OUT ? ConnectResult.TWO_OUTPUTS : ConnectResult.TWO_INPUTS;
		}
		return checkSystems(a, b, limits.maxSpeakers());
	}

	/** Which way the signal crosses the socket of {@code end}. */
	private static Direction direction(CableEnd end) {
		return end.device().plan().role(end.socket().socket()).port().direction();
	}

	/** Whether the systems of {@code a} and {@code b} may become one. */
	private ConnectResult checkSystems(CableEnd a, CableEnd b, int maxSpeakers) {
		if (sameDevice(a.socket().pos(), b.socket().pos())) {
			return ConnectResult.SAME_DEVICE;
		}
		Map<DevicePos, Device> joined = devicesWith(a);
		joined.putAll(devicesWith(b));
		long players = joined.values().stream().filter(Device::isPlayer).count();
		if (players > 1 && new SourceZones(store, systems, joined, a, b).meet()) {
			return ConnectResult.TWO_PLAYERS;
		}
		long speakers = joined.values().stream().filter(device -> device.kind().isPresent()).count();
		boolean tooMany = players > 0 && speakers > maxSpeakers;
		return tooMany ? ConnectResult.TOO_MANY : ConnectResult.CONNECTED;
	}

	/** Whether two positions are one device: the same block, or two blocks of one mixer table. */
	private boolean sameDevice(DevicePos a, DevicePos b) {
		return a.equals(b) || systems.table(a).filter(table -> table.indexOf(b) >= 0).isPresent();
	}

	/** The devices of the system {@code end} belongs to, with the device of {@code end} itself. */
	private Map<DevicePos, Device> devicesWith(CableEnd end) {
		Map<DevicePos, Device> found = new TreeMap<>();
		for (DevicePos pos : systems.system(end.socket().pos())) {
			Device known = store.device(pos);
			found.put(pos, known == null ? end.device() : known);
		}
		return found;
	}

	/**
	 * Why a cable may not be left hanging from {@code start}, or {@link ConnectResult#CONNECTED}.
	 *
	 * @param start the socket and its device
	 * @param cable the loose cable it would hold
	 * @param limits the server's limits
	 * @return the verdict
	 */
	ConnectResult checkLoose(CableEnd start, LooseCable cable, CableLimits limits) {
		if (store.taken(start.socket())) {
			return ConnectResult.NO_FREE_SOCKET;
		}
		List<Clip> clips = cable.clips();
		Vec from = SocketSpots.of(start.device(), start.socket().pos(), start.socket().socket());
		List<Vec> points = CableSpans.points(from, clips.subList(0, clips.size() - 1), cable.end().spot());
		return CableSpans.fits(points, limits.maxLength()) ? ConnectResult.CONNECTED : ConnectResult.TOO_FAR;
	}
}
