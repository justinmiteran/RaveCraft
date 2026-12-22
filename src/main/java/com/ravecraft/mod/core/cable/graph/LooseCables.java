package com.ravecraft.mod.core.cable.graph;

import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.Lay;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.SocketRef;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * The loose cables of a {@link CableGraph}: cables plugged at one socket only, hanging from their last clip. A live
 * view over its graph.
 */
public final class LooseCables {
	private final CableGraph graph;
	private final CableStore store;
	private final ConnectRules rules;

	/**
	 * A view over the loose cables of {@code graph}.
	 *
	 * @param graph the graph the edits go through
	 * @param store its cables
	 * @param rules the rules a cable must meet
	 */
	LooseCables(CableGraph graph, CableStore store, ConnectRules rules) {
		this.graph = graph;
		this.store = store;
		this.rules = rules;
	}

	/**
	 * Leaves a cable plugged at one socket, hanging from its last clip.
	 *
	 * @param start the socket and its device
	 * @param color the colour of the cable, or {@link Segment#NO_COLOR}
	 * @param clips the clips, ordered from the socket, the last one being the free end
	 * @param limits the server's limits
	 * @return {@link ConnectResult#CONNECTED}, {@link ConnectResult#NO_FREE_SOCKET} when the socket is taken, or
	 *         {@link ConnectResult#TOO_FAR} when some span is longer than the limit
	 */
	public ConnectResult leave(CableEnd start, int color, List<Clip> clips, CableLimits limits) {
		LooseCable cable = new LooseCable(start.socket(), color, clips);
		ConnectResult result = rules.checkLoose(start, cable, limits);
		if (result == ConnectResult.CONNECTED) {
			store.putDevice(start.socket().pos(), start.device());
			store.plugLoose(cable);
		}
		return result;
	}

	/**
	 * The loose cable plugged at a socket.
	 *
	 * @param socket the socket
	 * @return its loose cable, or nothing
	 */
	public Optional<LooseCable> at(SocketRef socket) {
		return Optional.ofNullable(store.loose(socket));
	}

	/**
	 * Every loose cable.
	 *
	 * @return a view of them, in socket order
	 */
	public Collection<LooseCable> all() {
		return store.allLoose();
	}

	/**
	 * Takes a loose cable back, to lay it on.
	 *
	 * @param socket the socket it is plugged into
	 * @return the cable that was there
	 */
	public Optional<LooseCable> resume(SocketRef socket) {
		LooseCable cable = store.loose(socket);
		if (cable == null) {
			return Optional.empty();
		}
		store.unplugLoose(cable);
		store.forgetAlone(socket.pos());
		return Optional.of(cable);
	}

	/**
	 * Welds a cable in hand onto a loose end. The cable laid is the lay, then the loose cable's clips in reverse, then
	 * the loose cable's socket; it is checked like {@link CableGraph#connect}, with the stored device of the loose
	 * cable.
	 *
	 * @param start the socket the lay is plugged into, and its device
	 * @param lay the cable in hand
	 * @param looseSocket the socket of the loose cable
	 * @param limits the server's limits
	 * @return {@link ConnectResult#CONNECTED}, or why nothing changed; {@link ConnectResult#NO_FREE_SOCKET} when no
	 *         loose cable is there
	 * @throws IllegalArgumentException when {@code start} is not the socket the lay is plugged into
	 */
	public ConnectResult join(CableEnd start, Lay lay, SocketRef looseSocket, CableLimits limits) {
		return LayEdits.join(graph, start, lay, looseSocket, limits);
	}
}
