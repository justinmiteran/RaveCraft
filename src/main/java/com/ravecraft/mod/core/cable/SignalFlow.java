package com.ravecraft.mod.core.cable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Walks the signal of a media player through its cables, breadth-first, output 0 then output 1. Each socket is
 * entered once, so a loop ends; a speaker reached through both its sockets is fed twice.
 */
final class SignalFlow {
	private final CableStore store;
	private final Set<SocketRef> entered = new HashSet<>();
	private final Map<DevicePos, SocketRef> firstEntry = new HashMap<>();
	private final Map<DevicePos, Fed> fed = new LinkedHashMap<>();
	private final Set<DevicePos> fedTwice = new HashSet<>();
	private final Queue<Arrival> pending = new ArrayDeque<>();

	private SignalFlow(CableStore store) {
		this.store = store;
	}

	/**
	 * Where the signal of a media player goes.
	 *
	 * @param store the cables
	 * @param player the media player; a device that is not one feeds nothing
	 * @return the flow
	 */
	static Flow from(CableStore store, DevicePos player) {
		SignalFlow walk = new SignalFlow(store);
		Device device = store.device(player);
		if (device != null && device.isPlayer()) {
			for (int output = 0; output < device.sockets(); output++) {
				walk.leave(new SocketRef(player, output), output, 1);
				walk.drain();
			}
		}
		return new Flow(new ArrayList<>(walk.fed.values()), walk.fedTwice);
	}

	private void leave(SocketRef socket, int output, int step) {
		Segment segment = store.segment(socket);
		if (segment != null) {
			pending.add(new Arrival(segment.other(socket), output, step));
		}
	}

	private void drain() {
		while (!pending.isEmpty()) {
			Arrival arrival = pending.remove();
			if (entered.add(arrival.socket())) {
				enter(arrival);
			}
		}
	}

	/** A device the store does not know is walked through as a two-socket speaker. */
	private void enter(Arrival arrival) {
		DevicePos pos = arrival.socket().pos();
		Device device = store.device(pos);
		if (device != null && device.isPlayer()) {
			return;
		}
		SocketRef first = firstEntry.putIfAbsent(pos, arrival.socket());
		if (first == null) {
			fed.put(pos, new Fed(pos, arrival.output(), arrival.step()));
		} else if (!first.equals(arrival.socket())) {
			fed.remove(pos);
			fedTwice.add(pos);
		}
		leave(new SocketRef(pos, 1 - arrival.socket().socket()), arrival.output(), arrival.step() + 1);
	}

	/**
	 * The signal entering a device.
	 *
	 * @param socket the socket it enters by
	 * @param output the player's output it comes from
	 * @param step the rank of this device on that output
	 */
	private record Arrival(SocketRef socket, int output, int step) {
	}
}
