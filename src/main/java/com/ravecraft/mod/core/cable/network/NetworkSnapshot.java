package com.ravecraft.mod.core.cable.network;

import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.device.SocketSpots;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.signal.Fed;
import com.ravecraft.mod.core.cable.signal.Flow;
import com.ravecraft.mod.core.cable.signal.Mute;
import com.ravecraft.mod.core.cable.signal.Signals;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * What the network tester shows of one cable system: its devices with their rank, its cables as anchor points, and a
 * summary. The lists are capped so the snapshot always fits one packet; the summary counts the whole system.
 *
 * @param devices the devices shown: players first, then by rank, then the rest by place; at most {@link #MAX_DEVICES}
 * @param wires the cables shown, at most {@link #MAX_WIRES} holding {@link #MAX_POINTS} points in all
 * @param summary the exact counts of the whole system
 * @param members every device of the system, caps ignored
 */
public record NetworkSnapshot(List<Node> devices, List<Wire> wires, Summary summary, Set<DevicePos> members) {
	/** The most devices a snapshot lists. */
	public static final int MAX_DEVICES = 64;
	/** The most cables a snapshot lists. */
	public static final int MAX_WIRES = 128;
	/** The most anchor points all the listed cables hold together. */
	public static final int MAX_POINTS = 4096;
	/** The rank of a device that is not a speaker behind a media player. */
	public static final int NO_RANK = 0;

	private static final int PLAYER_GROUP = 0;
	private static final int RANKED_GROUP = 1;
	private static final int OTHER_GROUP = 2;
	private static final Comparator<Node> ORDER = Comparator.comparingInt(NetworkSnapshot::group)
			.thenComparingInt(Node::rank).thenComparing(Node::pos);

	/** Copies the lists and the members. */
	public NetworkSnapshot {
		devices = List.copyOf(devices);
		wires = List.copyOf(wires);
		members = Collections.unmodifiableSet(new LinkedHashSet<>(members));
	}

	/**
	 * A device of the system.
	 *
	 * @param pos its block
	 * @param device what it is
	 * @param rank 1, 2… for a speaker behind a media player, in the order the sound reaches it; {@link #NO_RANK}
	 *        otherwise
	 * @param place its output and step behind the media player, {@link ChainPlace#NONE} otherwise
	 * @param mute why a speaker is silent, {@link Mute#NONE} for one that sounds and for a player or an amplifier
	 */
	public record Node(DevicePos pos, Device device, int rank, ChainPlace place, Mute mute) {
	}

	/**
	 * A cable of the system, as the points it passes through.
	 *
	 * @param from the socket it starts from
	 * @param clips its clips, from {@code from}; for a loose cable the last one is the free end
	 * @param to the socket it ends at, empty for a loose cable
	 * @param color its colour as 0xRRGGBB, or {@link Segment#NO_COLOR}
	 * @param place the place of the speaker it feeds, {@link ChainPlace#NONE} for a loose cable or one behind no
	 *        media player
	 */
	public record Wire(Vec from, List<Clip> clips, Optional<Vec> to, int color, ChainPlace place) {
		/** Copies the clips. */
		public Wire {
			clips = List.copyOf(clips);
		}

		/**
		 * Whether this cable hangs from one socket only.
		 *
		 * @return true when it has no second socket
		 */
		public boolean loose() {
			return to.isEmpty();
		}

		/**
		 * How many anchor points the cable has.
		 *
		 * @return its clips plus its one or two sockets
		 */
		public int points() {
			return clips.size() + (loose() ? 1 : 2);
		}

		/** The length of the straight spans between its points, in blocks. */
		private double length() {
			double length = 0;
			Vec last = from;
			for (Clip clip : clips) {
				length += last.distance(clip.spot());
				last = clip.spot();
			}
			Vec end = last;
			return length + to.map(socket -> end.distance(socket)).orElse(0.0);
		}
	}

	/**
	 * The exact counts of the whole system.
	 *
	 * @param player whether it has a media player
	 * @param speakers how many speakers it has
	 * @param amps how many amplifiers it has
	 * @param processors how many system processors it has
	 * @param splitters how many line splitters it has
	 * @param muted how many of its speakers stay silent
	 * @param loose how many loose cables hang from it
	 * @param length the length of all its cables, rounded to the block
	 * @param partial whether some devices or cables were left out of the lists
	 */
	public record Summary(boolean player, int speakers, int amps, int processors, int splitters, int muted,
			int loose, int length, boolean partial) {
	}

	/**
	 * The snapshot of the system a device belongs to.
	 *
	 * @param graph the cables of the world
	 * @param anchor any device of the system
	 * @return the snapshot, or nothing when no cable holds a device there
	 */
	public static Optional<NetworkSnapshot> of(CableGraph graph, DevicePos anchor) {
		if (graph.device(anchor).isEmpty() || !hasCable(graph, anchor)) {
			return Optional.empty();
		}
		Set<DevicePos> members = graph.systems().system(anchor);
		Flow flow = new Signals(graph).systemFlow(anchor);
		Map<DevicePos, ChainPlace> places = places(flow);
		List<Node> nodes = nodes(graph, members, places, flow);
		List<Wire> all = wires(graph, members, places);
		List<Wire> kept = capped(all);
		boolean partial = nodes.size() > MAX_DEVICES || kept.size() < all.size();
		Summary summary = summary(nodes, all, partial);
		return Optional.of(new NetworkSnapshot(nodes.subList(0, Math.min(nodes.size(), MAX_DEVICES)), kept, summary,
				members));
	}

	private static boolean hasCable(CableGraph graph, DevicePos pos) {
		return !graph.segments(pos).isEmpty() || !looseOf(graph, pos).isEmpty();
	}

	/** The members as nodes with their rank, in display order. */
	private static List<Node> nodes(CableGraph graph, Set<DevicePos> members, Map<DevicePos, ChainPlace> places,
			Flow flow) {
		Map<DevicePos, Integer> ranks = ranks(flow);
		List<Node> nodes = new ArrayList<>(members.size());
		for (DevicePos pos : members) {
			Device device = graph.device(pos).orElseThrow();
			Mute mute = device.kind().isEmpty() ? Mute.NONE : flow.mute(pos);
			nodes.add(new Node(pos, device, ranks.getOrDefault(pos, NO_RANK), places.getOrDefault(pos, ChainPlace.NONE),
					mute));
		}
		nodes.sort(ORDER);
		return nodes;
	}

	/** The rank of each speaker that sounds behind the media players, in the order the sound reaches them. */
	private static Map<DevicePos, Integer> ranks(Flow flow) {
		Map<DevicePos, Integer> ranks = new HashMap<>();
		for (DevicePos speaker : flow.speakers()) {
			ranks.putIfAbsent(speaker, ranks.size() + 1);
		}
		return ranks;
	}

	/** The output and step of each speaker that sounds behind the media players. */
	private static Map<DevicePos, ChainPlace> places(Flow flow) {
		Map<DevicePos, ChainPlace> places = new HashMap<>();
		for (Fed fed : flow.fed()) {
			places.put(fed.pos(), new ChainPlace(fed.output() + 1, fed.step()));
		}
		return places;
	}

	/**
	 * The place of the speaker a cable feeds: the later of its two ends on one output. An end with no place is the
	 * media player only when the other end is the first speaker of an output.
	 */
	private static ChainPlace placeOf(Segment segment, Map<DevicePos, ChainPlace> places) {
		ChainPlace a = places.getOrDefault(segment.a().pos(), ChainPlace.NONE);
		ChainPlace b = places.getOrDefault(segment.b().pos(), ChainPlace.NONE);
		ChainPlace far = a.step() >= b.step() ? a : b;
		ChainPlace near = far == a ? b : a;
		boolean linked = near.equals(ChainPlace.NONE) ? far.step() == 1 : near.output() == far.output();
		return linked ? far : ChainPlace.NONE;
	}

	private static int group(Node node) {
		if (node.device().isPlayer()) {
			return PLAYER_GROUP;
		}
		return node.rank() == NO_RANK ? OTHER_GROUP : RANKED_GROUP;
	}

	/** Every cable of the members, each once, then their loose cables. */
	private static List<Wire> wires(CableGraph graph, Set<DevicePos> members, Map<DevicePos, ChainPlace> places) {
		Set<SocketRef> seen = new TreeSet<>();
		List<Wire> wires = new ArrayList<>();
		Set<DevicePos> sorted = new TreeSet<>(members);
		for (DevicePos pos : sorted) {
			for (Segment segment : graph.segments(pos)) {
				SocketRef first = segment.a().compareTo(segment.b()) < 0 ? segment.a() : segment.b();
				if (seen.add(first)) {
					wires.add(new Wire(spot(graph, first), segment.clipsFrom(first),
							Optional.of(spot(graph, segment.other(first))), segment.color(), placeOf(segment, places)));
				}
			}
		}
		for (DevicePos pos : sorted) {
			for (LooseCable cable : looseOf(graph, pos)) {
				wires.add(new Wire(spot(graph, cable.socket()), cable.clips(), Optional.empty(), cable.color(),
						ChainPlace.NONE));
			}
		}
		return wires;
	}

	private static List<LooseCable> looseOf(CableGraph graph, DevicePos pos) {
		int sockets = graph.device(pos).map(Device::plan).orElse(SocketPlan.SPEAKER).size();
		List<LooseCable> found = new ArrayList<>(sockets);
		for (int socket = 0; socket < sockets; socket++) {
			graph.loose().at(new SocketRef(pos, socket)).ifPresent(found::add);
		}
		return found;
	}

	/** The first cables, as long as they stay under {@link #MAX_WIRES} and {@link #MAX_POINTS}. */
	private static List<Wire> capped(List<Wire> all) {
		List<Wire> kept = new ArrayList<>();
		int points = 0;
		for (Wire wire : all) {
			if (kept.size() >= MAX_WIRES || points + wire.points() > MAX_POINTS) {
				break;
			}
			kept.add(wire);
			points += wire.points();
		}
		return kept;
	}

	private static Summary summary(List<Node> nodes, List<Wire> all, boolean partial) {
		boolean player = nodes.stream().anyMatch(node -> node.device().isPlayer());
		int speakers = (int) nodes.stream().filter(node -> node.device().kind().isPresent()).count();
		int amps = (int) nodes.stream().filter(node -> node.device() instanceof Device.Amplifier).count();
		int processors = (int) nodes.stream().filter(node -> node.device() instanceof Device.Processor).count();
		int splitters = (int) nodes.stream().filter(node -> node.device() instanceof Device.Splitter).count();
		int muted = (int) nodes.stream().filter(node -> node.mute() != Mute.NONE).count();
		int loose = (int) all.stream().filter(Wire::loose).count();
		double length = all.stream().mapToDouble(Wire::length).sum();
		return new Summary(player, speakers, amps, processors, splitters, muted, loose, (int) Math.round(length), partial);
	}

	/** Where a socket of a known device is, in the world. */
	private static Vec spot(CableGraph graph, SocketRef socket) {
		return SocketSpots.of(graph.device(socket.pos()).orElseThrow(), socket.pos(), socket.socket());
	}
}
