package com.ravecraft.mod.core.cable;

import java.util.List;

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
	 * nearest to it, and the others fall. See {@link CableRemovals}.
	 *
	 * @param pos the device
	 * @return the loose cables left and the items that fall
	 */
	public Removal remove(DevicePos pos) {
		return CableRemovals.remove(graph, pos);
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
		return store.device(to) == null && CableMoves.fits(graph, from, to, limits.maxLength());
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
		held.forEach(segment -> store.plugSegment(CableMoves.moved(segment, from, to)));
		CableMoves.carryLoose(graph, from, to);
		store.removeDevice(from);
		store.putDevice(to, device);
	}
}
