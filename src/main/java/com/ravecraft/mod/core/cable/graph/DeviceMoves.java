package com.ravecraft.mod.core.cable.graph;

import com.ravecraft.mod.core.cable.clip.Removal;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketRef;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Devices of a {@link CableGraph} that leave or move, taking their cables along. A live view over its graph.
 */
public final class DeviceMoves {
	private final CableGraph graph;
	private final CableStore store;

	/**
	 * A view over the devices of {@code graph}.
	 *
	 * @param graph the graph the edits go through
	 * @param store its cables
	 */
	DeviceMoves(CableGraph graph, CableStore store) {
		this.graph = graph;
		this.store = store;
	}

	/**
	 * Takes a device out of the graph. Each of its cables with clips stays as a loose cable hanging from the clip
	 * nearest to it, and the others fall. See {@link DeviceEdits}.
	 *
	 * @param pos the device
	 * @return the loose cables left and the items that fall
	 */
	public Removal remove(DevicePos pos) {
		return DeviceEdits.remove(graph, pos);
	}

	/**
	 * Unplugs whatever cable a socket holds, as when its device goes: a clipped cable hangs from its far side, and an
	 * unclipped one falls.
	 *
	 * @param socket the socket
	 * @return the loose cable left and the items that fall
	 */
	public Removal release(SocketRef socket) {
		return DeviceEdits.release(graph, socket);
	}

	/**
	 * Whether a device may move with its cables. A cable already over the limit may still get shorter.
	 *
	 * @param from where the device is
	 * @param to where it would go
	 * @param limits the server's limits
	 * @return true when no cable would be too long and the place is free
	 */
	public boolean canMove(DevicePos from, DevicePos to, CableLimits limits) {
		return store.device(to) == null && DeviceEdits.fits(graph, Set.of(from),
				pos -> pos.equals(from) ? to : pos, limits.maxLength());
	}

	/**
	 * Whether several devices may move up or down together with their cables. Clips stay where they are. A cable
	 * already over the limit may still get shorter.
	 *
	 * @param moving where the devices are
	 * @param dy how many blocks they go up, negative to go down
	 * @param limits the server's limits
	 * @return true when no cable would be too long and no device outside {@code moving} is in the way
	 */
	public boolean canShift(Set<DevicePos> moving, int dy, CableLimits limits) {
		UnaryOperator<DevicePos> to = pos -> moving.contains(pos) ? new DevicePos(pos.x(), pos.y() + dy, pos.z()) : pos;
		boolean free = moving.stream().map(to).allMatch(pos -> moving.contains(pos) || store.device(pos) == null);
		return free && DeviceEdits.fits(graph, moving, to, limits.maxLength());
	}

	/**
	 * Moves the cable of one socket, wired or loose, to a free socket of another device, as when a role passes from one
	 * mixer block to the next. The cable keeps its clips and its far end.
	 *
	 * @param from the socket that holds the cable
	 * @param to the free socket it goes to
	 * @param limits the server's limits
	 * @return true when the cable moved; false when it would stretch too far or {@code to} is taken, and nothing changed
	 */
	public boolean moveSocket(SocketRef from, SocketRef to, CableLimits limits) {
		return DeviceEdits.moveSocket(graph, from, to, limits.maxLength());
	}

	/**
	 * Moves a device with its cables, without checking them.
	 *
	 * @param from where the device is
	 * @param to where it goes
	 */
	public void move(DevicePos from, DevicePos to) {
		Device device = store.device(from);
		if (device == null) {
			return;
		}
		List<Segment> held = graph.segments(from);
		held.forEach(store::unplugSegment);
		held.forEach(segment -> store.plugSegment(DeviceEdits.moved(segment, from, to)));
		DeviceEdits.carryLoose(graph, from, to);
		store.removeDevice(from);
		store.putDevice(to, device);
	}
}
