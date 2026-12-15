package com.ravecraft.mod.core.cable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;

/**
 * The systems of a {@link CableGraph}, read along its cables: a system is every device linked to another, with one
 * media player, or several joined by a mixer. A live view: it follows the graph as cables are laid and unplugged.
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
		return players(pos).stream().findFirst();
	}

	/**
	 * The media players of a device's system.
	 *
	 * @param pos any device of the system
	 * @return its media players, in the order the system is walked from {@code pos}
	 */
	public List<DevicePos> players(DevicePos pos) {
		return system(pos).stream().filter(this::isPlayer).toList();
	}

	/**
	 * Where the signals of every media player of a system go, as one flow.
	 *
	 * @param pos any device of the system
	 * @return the merged flow
	 */
	public Flow systemFlow(DevicePos pos) {
		return Flow.merge(players(pos).stream().map(this::flow).toList());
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
	 * Every path the signal of a media player takes to each speaker, through the mixer tables.
	 *
	 * @param player the media player
	 * @return the paths of each speaker
	 */
	public Map<DevicePos, List<MixPath>> paths(DevicePos player) {
		return MixPaths.of(store, player);
	}

	/**
	 * Whether a cable may plug into a socket: always, except on a mixer block, where its role in its table decides.
	 *
	 * @param socket the socket
	 * @return false for a socket the block does not have in its role
	 */
	public boolean pluggable(SocketRef socket) {
		return !(store.device(socket.pos()) instanceof Device.Mixer mixer) || table(socket.pos())
				.map(table -> mixer.model().active(socket.socket(), table.master().equals(socket.pos()))).orElse(true);
	}

	/**
	 * The mixer table a block belongs to.
	 *
	 * @param pos the block
	 * @return its table, or nothing when the block is not a mixer
	 */
	public Optional<MixerTables.Table> table(DevicePos pos) {
		return store.device(pos) instanceof Device.Mixer mixer ? Optional.of(MixerRoutes.tableOf(store, pos, mixer))
				: Optional.empty();
	}

	/**
	 * Every device linked to one, directly or not: by cables, or by being blocks of one mixer table.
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
			for (DevicePos next : linked(pending.remove())) {
				if (found.add(next)) {
					pending.add(next);
				}
			}
		}
		return found;
	}

	/** The devices at the far end of a device's cables, and for a mixer block the other blocks of its table. */
	private List<DevicePos> linked(DevicePos device) {
		List<DevicePos> next = new ArrayList<>();
		for (int socket = 0; socket < socketsOf(device); socket++) {
			SocketRef here = new SocketRef(device, socket);
			Segment segment = store.segment(here);
			if (segment != null) {
				next.add(segment.other(here).pos());
			}
		}
		if (store.device(device) instanceof Device.Mixer mixer) {
			next.addAll(MixerRoutes.tableOf(store, device, mixer).blocks());
		}
		return next;
	}

	/** A device the store does not know counts as two sockets. */
	private int socketsOf(DevicePos pos) {
		Device device = store.device(pos);
		return device == null ? Device.TWO_SOCKETS : device.sockets();
	}
}
