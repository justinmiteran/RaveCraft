package com.ravecraft.mod.core.cable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The systems of a {@link CableGraph}, read along its cables: a system is a single line of devices with at most one
 * media player somewhere along it. A live view: it follows the graph as cables are laid and unplugged.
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
	 * The speakers of one output of a media player.
	 *
	 * @param player the media player
	 * @param socket the output
	 * @return its speakers, nearest first
	 */
	public List<DevicePos> output(DevicePos player, int socket) {
		List<DevicePos> found = new ArrayList<>();
		SocketRef end = new SocketRef(player, socket);
		Segment segment = store.segment(end);
		while (segment != null) {
			SocketRef entry = segment.other(end);
			found.add(entry.pos());
			end = entry.opposite();
			segment = store.segment(end);
		}
		return found;
	}

	/**
	 * Every speaker of a media player.
	 *
	 * @param player the media player
	 * @return the speakers of output 0, then those of output 1
	 */
	public List<DevicePos> speakers(DevicePos player) {
		List<DevicePos> found = new ArrayList<>(output(player, 0));
		found.addAll(output(player, 1));
		return found;
	}

	/**
	 * Every device linked to one, directly or not.
	 *
	 * @param pos the device
	 * @return the devices of its system, itself included
	 */
	public Set<DevicePos> system(DevicePos pos) {
		Set<DevicePos> found = new LinkedHashSet<>();
		found.add(pos);
		found.addAll(speakers(pos));
		return found;
	}
}
