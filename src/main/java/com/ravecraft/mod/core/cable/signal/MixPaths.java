package com.ravecraft.mod.core.cable.signal;

import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.device.SocketRole;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every path the signal of a media player takes to each speaker, depth-first, output 0 then output 1. Unlike
 * {@link SignalFlow}, which finds whether a speaker sounds, it keeps every way through the mixer tables, so a client can
 * apply the settings of each voie the signal crosses. A path enters each socket once and each table once.
 */
public final class MixPaths {
	/** The most paths kept for one speaker. */
	public static final int MAX_PER_SPEAKER = 16;
	/** The most tables a path crosses. */
	public static final int MAX_HOPS = 4;
	/**
	 * The most cables followed. Only a chain of more tables than {@link #MAX_HOPS}, wired by most of its outputs, gets
	 * there: its speakers are out of reach anyway.
	 */
	static final int MAX_STEPS = 20_000;

	private final CableGraph graph;
	private final SpeakersAhead ahead;
	private final Map<DevicePos, List<MixPath>> found = new LinkedHashMap<>();
	private int steps;

	private MixPaths(CableGraph graph) {
		this.graph = graph;
		this.ahead = new SpeakersAhead(graph);
	}

	/**
	 * The paths from a media player to each speaker it reaches.
	 *
	 * @param graph the cables and devices
	 * @param player the media player
	 * @return the paths of each speaker, at most {@link #MAX_PER_SPEAKER} each
	 */
	static Map<DevicePos, List<MixPath>> of(CableGraph graph, DevicePos player) {
		return Map.copyOf(walk(graph, player).found);
	}

	/** How many cables {@link #of} follows: what it costs. */
	static int steps(CableGraph graph, DevicePos player) {
		return walk(graph, player).steps;
	}

	private static MixPaths walk(CableGraph graph, DevicePos player) {
		MixPaths walk = new MixPaths(graph);
		Device device = graph.device(player).orElse(null);
		if (device != null && device.isPlayer()) {
			for (int output : device.plan().sockets(Port.PLAYER_OUT)) {
				walk.leave(new SocketRef(player, output), new Walk(output, List.of(), Set.of(), Set.of(), false));
			}
		}
		return walk;
	}

	/**
	 * Follows the cable out of {@code socket}, unless the walk already entered the socket at its other end or no speaker
	 * after it takes another path.
	 */
	private void leave(SocketRef socket, Walk walk) {
		Segment segment = graph.at(socket).orElse(null);
		if (segment == null) {
			return;
		}
		SocketRef in = segment.other(socket);
		if (steps >= MAX_STEPS || walk.entered().contains(in) || !roomAhead(in)) {
			return;
		}
		steps++;
		Set<SocketRef> entered = new HashSet<>(walk.entered());
		entered.add(in);
		enter(in, new Walk(walk.output(), walk.hops(), walk.tables(), Set.copyOf(entered), walk.powered()));
	}

	/** Whether a speaker after {@code in} still takes paths. */
	private boolean roomAhead(SocketRef in) {
		for (DevicePos speaker : ahead.of(in)) {
			if (found.getOrDefault(speaker, List.of()).size() < MAX_PER_SPEAKER) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Goes into a device as {@link SignalPassage} says: through an amplifier's channels, a processor's or a splitter's outputs or
	 * a mixer table, or records the path at a speaker and goes on out of its other socket.
	 */
	private void enter(SocketRef in, Walk walk) {
		switch (SignalPassage.of(graph, in, walk.powered())) {
			case SignalPassage.Stopped _ -> {
				// Nothing goes on.
			}
			case SignalPassage.Sounded sounded -> reach(in, sounded.out(), walk);
			case SignalPassage.Amplified amplified ->
					amplified.channels().forEach(channel -> leave(channel.output(), walk.amplified()));
			case SignalPassage.Mixed mixed -> cross(in, mixed.route(), walk);
			case SignalPassage.Processed processed -> processed.outputs().forEach(output -> leave(output.out(), walk));
			case SignalPassage.Copied copied -> copied.outputs().forEach(out -> leave(out, walk));
		}
	}

	/** Records the path at a speaker, and goes on out of its other socket {@code out}. */
	private void reach(SocketRef in, SocketRef out, Walk walk) {
		List<MixPath> paths = found.computeIfAbsent(in.pos(), pos -> new ArrayList<>());
		// Full: every walk recorded here already went on, so whatever is chained after is full too.
		if (paths.size() < MAX_PER_SPEAKER) {
			paths.add(new MixPath(walk.output(), walk.hops()));
			leave(out, walk);
		}
	}

	/** Leaves the table by each Master side the voie feeds, every Aux and every Matrix, unless the walk crossed it
	 * or is too long. A Matrix takes one path, not one per output it mixes: those would fill a speaker's paths. */
	private void cross(SocketRef in, MixerRoutes.Route route, Walk walk) {
		if (walk.tables().contains(route.master()) || walk.hops().size() >= MAX_HOPS) {
			return;
		}
		Set<DevicePos> tables = new HashSet<>(walk.tables());
		tables.add(route.master());
		SocketPlan plan = route.model().plan();
		SocketRole voie = plan.role(in.socket());
		int side = voie.side().index();
		boolean monoCopy = route.masterOuts().size() > 1;
		for (SocketRef out : route.masterOuts()) {
			go(out, walk, tables, new Hop(in.pos(), voie.number(), side, monoCopy, HopOut.of(plan.role(out.socket())), out.pos(),
					0, -1, route.table()));
		}
		for (int send = 0; send < route.auxes().size(); send++) {
			SocketRef out = route.auxes().get(send);
			go(out, walk, tables, new Hop(in.pos(), voie.number(), side, monoCopy, HopOut.AUX, out.pos(),
					plan.role(out.socket()).number(), send, route.table()));
		}
		for (SocketRef out : route.matrices()) {
			SocketRole matrix = plan.role(out.socket());
			go(out, walk, tables, new Hop(in.pos(), voie.number(), side, monoCopy, HopOut.of(matrix), out.pos(), matrix.number(), -1,
					route.table()));
		}
	}

	private void go(SocketRef out, Walk walk, Set<DevicePos> tables, Hop hop) {
		List<Hop> hops = new ArrayList<>(walk.hops());
		hops.add(hop);
		leave(out, new Walk(walk.output(), List.copyOf(hops), Set.copyOf(tables), walk.entered(), false));
	}

	/**
	 * Where a walk stands.
	 *
	 * @param output the player's output it left by
	 * @param hops the tables it crossed, in order
	 * @param tables the Masters of those tables
	 * @param entered the sockets it entered
	 * @param powered whether it left an amplifier, so only speakers take it
	 */
	private record Walk(int output, List<Hop> hops, Set<DevicePos> tables, Set<SocketRef> entered, boolean powered) {
		/** The same walk out of an amplifier. */
		Walk amplified() {
			return new Walk(output, hops, tables, entered, true);
		}
	}
}
