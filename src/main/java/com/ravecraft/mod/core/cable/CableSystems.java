package com.ravecraft.mod.core.cable;

import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;

/**
 * The systems of a {@link CableGraph}, read along its cables: a system is every device linked to another, with at
 * most one media player. A live view: it follows the graph as cables are laid and unplugged.
 */
public final class CableSystems {
	private final CableStore store;

	/**
	 * A view over the cables of {@code store}.
	 *
	 * @param store the graph's cables
	 */
	CableSystems(CableStore store) {
		this.store = store;
	}

	/**
	 * The media player of a device's system.
	 *
	 * @param pos any device of the system
	 * @return its media player, if it has one
	 */
	public Optional<DevicePos> playerOf(DevicePos pos) {
		return system(pos).stream().filter(this::isPlayer).findFirst();
	}

	private boolean isPlayer(DevicePos pos) {
		Device device = store.device(pos);
		return device != null && device.isPlayer();
	}

	/**
	 * Where the signal of a media player goes.
	 *
	 * @param player the media player
	 * @return the speakers it feeds and those it feeds twice
	 */
	public Flow flow(DevicePos player) {
		return SignalFlow.from(store, player);
	}

	/**
	 * Every device linked to one, directly or not.
	 *
	 * @param pos the device
	 * @return the devices of its system, itself included
	 */
	public Set<DevicePos> system(DevicePos pos) {
		Set<DevicePos> found = new LinkedHashSet<>();
		Queue<DevicePos> pending = new ArrayDeque<>();
		found.add(pos);
		pending.add(pos);
		while (!pending.isEmpty()) {
			DevicePos device = pending.remove();
			for (int socket = 0; socket < socketsOf(device); socket++) {
				SocketRef here = new SocketRef(device, socket);
				Segment segment = store.segment(here);
				if (segment != null && found.add(segment.other(here).pos())) {
					pending.add(segment.other(here).pos());
				}
			}
		}
		return found;
	}

	/** A device the store does not know counts as two sockets. */
	private int socketsOf(DevicePos pos) {
		Device device = store.device(pos);
		return device == null ? Device.TWO_SOCKETS : device.sockets();
	}
}
