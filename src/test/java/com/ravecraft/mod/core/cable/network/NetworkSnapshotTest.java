package com.ravecraft.mod.core.cable.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.device.SocketSpots;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.CableLimits;
import com.ravecraft.mod.core.cable.graph.SavedCables;
import com.ravecraft.mod.core.cable.signal.Mute;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class NetworkSnapshotTest {
	private static final DevicePos P = at(0);
	private static final DevicePos A = at(2);
	private static final DevicePos B = at(4);
	private static final DevicePos C = at(6);

	private static Device speaker() {
		return Device.speaker(SpeakerKind.BOOKSHELF, Facing4.NORTH);
	}

	private static Device player() {
		return Device.player(Facing4.NORTH, true);
	}

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	private static Segment link(DevicePos a, int sa, DevicePos b, int sb) {
		return new Segment(new SocketRef(a, sa), new SocketRef(b, sb), Segment.NO_COLOR);
	}

	private static Clip clipAt(double x, double y, double z) {
		return new Clip(new DevicePos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)), ClipFace.UP,
				new Vec(x, y, z));
	}

	/** Player P; A then B on its output 0; C on its output 1. */
	private static CableGraph twoOutputs() {
		Map<DevicePos, Device> devices = Map.of(P, player(), A, speaker(), B, speaker(), C, speaker());
		return SavedCables.restore(devices, List.of(link(P, 0, A, 0), link(A, 1, B, 0), link(P, 1, C, 0)));
	}

	private static Map<DevicePos, Integer> ranks(NetworkSnapshot snapshot) {
		return snapshot.devices().stream()
				.collect(Collectors.toMap(NetworkSnapshot.Node::pos, NetworkSnapshot.Node::rank));
	}

	private static int points(NetworkSnapshot snapshot) {
		return snapshot.wires().stream().mapToInt(NetworkSnapshot.Wire::points).sum();
	}

	private static Device top() {
		return Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH);
	}

	private static Device amp(AmpMode mode) {
		return Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT.withMode(0, mode));
	}

	private static NetworkSnapshot.Node node(NetworkSnapshot snapshot, DevicePos pos) {
		return snapshot.devices().stream().filter(n -> n.pos().equals(pos)).findFirst().orElseThrow();
	}

	@Test
	void aTopWithoutAmpIsMutedNoAmp() {
		CableGraph graph = SavedCables.restore(Map.of(P, player(), A, top()), List.of(link(P, 0, A, 0)));
		NetworkSnapshot snapshot = NetworkSnapshot.of(graph, A).orElseThrow();
		assertEquals(Mute.NO_AMP, node(snapshot, A).mute());
		assertEquals(NetworkSnapshot.NO_RANK, node(snapshot, A).rank());
		assertEquals(1, snapshot.summary().muted());
	}

	@Test
	void ampsDoNotTakeARank() {
		CableGraph graph = SavedCables.restore(Map.of(P, player(), A, amp(AmpMode.STEREO), B, top(), C, top()),
				List.of(link(P, 0, A, 0), link(A, 2, B, 0), link(B, 1, C, 0)));
		NetworkSnapshot snapshot = NetworkSnapshot.of(graph, P).orElseThrow();
		assertEquals(Map.of(P, NetworkSnapshot.NO_RANK, A, NetworkSnapshot.NO_RANK, B, 1, C, 2), ranks(snapshot));
		assertEquals(new ChainPlace(1, 1), node(snapshot, B).place());
		assertEquals(new ChainPlace(1, 2), node(snapshot, C).place());
		assertEquals(Mute.NONE, node(snapshot, A).mute());
		assertEquals(1, snapshot.summary().amps());
		assertEquals(2, snapshot.summary().speakers());
		assertEquals(0, snapshot.summary().muted());
	}

	@Test
	void aProcessorIsALinkOfTheSystem() {
		DevicePos amp = at(8);
		CableGraph graph = SavedCables.restore(Map.of(P, player(), A, Device.processor(Facing4.NORTH,
				ProcessorSettings.DEFAULT), amp, amp(AmpMode.STEREO), B, top()),
				List.of(link(P, 0, A, 0), link(A, 2, amp, 0), link(amp, 2, B, 0)));
		NetworkSnapshot snapshot = NetworkSnapshot.of(graph, B).orElseThrow();
		assertEquals(Map.of(P, NetworkSnapshot.NO_RANK, A, NetworkSnapshot.NO_RANK, amp, NetworkSnapshot.NO_RANK, B, 1),
				ranks(snapshot));
		assertEquals(Mute.NONE, node(snapshot, B).mute());
		assertEquals(1, snapshot.summary().processors());
		assertEquals(1, snapshot.summary().amps());
		assertEquals(1, snapshot.summary().speakers());
	}

	@Test
	void parallelOutputBCarriesTheLetterOfInputA() {
		CableGraph graph = SavedCables.restore(Map.of(P, player(), A, amp(AmpMode.PARALLEL), B, top(), C, top()),
				List.of(link(P, 0, A, 0), link(A, 2, B, 0), link(A, 3, C, 0)));
		NetworkSnapshot snapshot = NetworkSnapshot.of(graph, P).orElseThrow();
		assertEquals(1, node(snapshot, B).place().output());
		assertEquals(1, node(snapshot, C).place().output());
	}

	@Test
	void ranksFollowTheOutputsOfThePlayer() {
		NetworkSnapshot snapshot = NetworkSnapshot.of(twoOutputs(), B).orElseThrow();
		assertEquals(Map.of(A, 1, B, 2, C, 3, P, NetworkSnapshot.NO_RANK), ranks(snapshot));
		assertEquals(P, snapshot.devices().get(0).pos());
		assertTrue(snapshot.summary().player());
		assertEquals(3, snapshot.summary().speakers());
		assertEquals(3, snapshot.wires().size());
		assertFalse(snapshot.summary().partial());
	}

	@Test
	void aSystemWithoutPlayerHasNoRanks() {
		CableGraph graph = SavedCables.restore(Map.of(A, speaker(), B, speaker()), List.of(link(A, 1, B, 0)));
		NetworkSnapshot snapshot = NetworkSnapshot.of(graph, A).orElseThrow();
		assertEquals(Map.of(A, NetworkSnapshot.NO_RANK, B, NetworkSnapshot.NO_RANK), ranks(snapshot));
		assertFalse(snapshot.summary().player());
		assertEquals(2, snapshot.summary().speakers());
	}

	@Test
	void walksBothWaysFromASpeaker() {
		NetworkSnapshot snapshot = NetworkSnapshot.of(twoOutputs(), C).orElseThrow();
		assertEquals(Set.of(P, A, B, C), snapshot.members());
		assertEquals(4, snapshot.devices().size());
	}

	@Test
	void looseCablesBelongToTheirDevice() {
		List<Clip> clips = List.of(clipAt(5.5, 1.5, 0.5), clipAt(6.5, 1.5, 0.5));
		LooseCable loose = new LooseCable(new SocketRef(B, 1), Segment.NO_COLOR, clips);
		CableGraph graph = SavedCables.restore(Map.of(A, speaker(), B, speaker()), List.of(link(A, 1, B, 0)), List.of(loose));
		NetworkSnapshot snapshot = NetworkSnapshot.of(graph, A).orElseThrow();
		List<NetworkSnapshot.Wire> hanging = snapshot.wires().stream().filter(NetworkSnapshot.Wire::loose).toList();
		assertEquals(1, hanging.size());
		assertEquals(Optional.empty(), hanging.get(0).to());
		assertEquals(clips, hanging.get(0).clips());
		assertEquals(SocketSpots.of(graph.device(B).orElseThrow(), B, 1), hanging.get(0).from());
		assertEquals(3, hanging.get(0).points());
		assertEquals(1, snapshot.summary().loose());
	}

	/** Two straight spans of about hypot(5, 3) through one clip, rounded once (about 12 blocks). */
	@Test
	void lengthSumsStraightSpans() {
		DevicePos player = new DevicePos(0, 64, 0);
		DevicePos speaker = new DevicePos(10, 64, 0);
		Device top = Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH);
		Map<DevicePos, Device> devices = Map.of(player, player(), speaker, top);
		Vec from = SocketSpots.of(player(), player, 0);
		Vec to = SocketSpots.of(top, speaker, 0);
		Clip middle = clipAt((from.x() + to.x()) / 2, (from.y() + to.y()) / 2 + 3, (from.z() + to.z()) / 2);
		Segment segment = new Segment(new SocketRef(player, 0), new SocketRef(speaker, 0), Segment.NO_COLOR,
				List.of(middle));
		CableGraph graph = SavedCables.restore(devices, List.of(segment));
		long expected = Math.round(from.distance(middle.spot()) + middle.spot().distance(to));
		NetworkSnapshot snapshot = NetworkSnapshot.of(graph, player).orElseThrow();
		assertEquals(11, expected);
		assertEquals(expected, snapshot.summary().length());
		assertEquals(3, points(snapshot));
	}

	@Test
	void aLoneDeviceIsNoSystem() {
		CableGraph graph = new CableGraph();
		graph.loose().leave(new CableEnd(new SocketRef(A, 0), speaker()), Segment.NO_COLOR, List.of(clipAt(2.5, 1.5, 0.5)),
				new CableLimits(12, 3, Segment.MAX_CLIPS));
		graph.loose().resume(new SocketRef(A, 0));
		assertEquals(Optional.empty(), NetworkSnapshot.of(graph, A));
		assertEquals(Optional.empty(), NetworkSnapshot.of(twoOutputs(), at(100)));
	}

	@Test
	void capsKeepCountsExact() {
		Map<DevicePos, Device> devices = new TreeMap<>(Map.of(P, player()));
		List<Segment> segments = new ArrayList<>();
		SocketRef end = new SocketRef(P, 0);
		for (int i = 1; i <= 70; i++) {
			DevicePos speaker = at(2 * i);
			devices.put(speaker, speaker());
			segments.add(new Segment(end, new SocketRef(speaker, 0), Segment.NO_COLOR));
			end = new SocketRef(speaker, 1);
		}
		NetworkSnapshot snapshot = NetworkSnapshot.of(SavedCables.restore(devices, segments), at(20)).orElseThrow();
		assertEquals(NetworkSnapshot.MAX_DEVICES, snapshot.devices().size());
		assertTrue(snapshot.wires().size() <= NetworkSnapshot.MAX_WIRES);
		assertEquals(70, snapshot.summary().speakers());
		assertTrue(snapshot.summary().partial());
		assertTrue(points(snapshot) <= NetworkSnapshot.MAX_POINTS);
		assertEquals(71, snapshot.members().size());
	}

	@Test
	void pointsCapCutsWires() {
		Map<DevicePos, Device> devices = new TreeMap<>();
		List<Segment> segments = new ArrayList<>();
		devices.put(at(0), speaker());
		double length = 0;
		for (int i = 1; i < 40; i++) {
			devices.put(at(2 * i), speaker());
			SocketRef from = new SocketRef(at(2 * i - 2), 1);
			SocketRef to = new SocketRef(at(2 * i), 0);
			Vec start = SocketSpots.of(speaker(), from.pos(), 1);
			Vec stop = SocketSpots.of(speaker(), to.pos(), 0);
			List<Clip> clips = new ArrayList<>();
			for (int k = 1; k <= 120; k++) {
				double t = k / 121.0;
				clips.add(clipAt(start.x() + (stop.x() - start.x()) * t, start.y(), start.z()));
			}
			segments.add(new Segment(from, to, Segment.NO_COLOR, clips));
			length += start.distance(stop);
		}
		NetworkSnapshot snapshot = NetworkSnapshot.of(SavedCables.restore(devices, segments), at(0)).orElseThrow();
		assertTrue(points(snapshot) <= NetworkSnapshot.MAX_POINTS);
		assertTrue(snapshot.wires().size() < 39);
		assertTrue(snapshot.summary().partial());
		assertEquals(Math.round(length), snapshot.summary().length());
	}

	@Test
	void placesFollowTheOutputs() {
		NetworkSnapshot snapshot = NetworkSnapshot.of(twoOutputs(), A).orElseThrow();
		Map<DevicePos, ChainPlace> places = snapshot.devices().stream()
				.collect(Collectors.toMap(NetworkSnapshot.Node::pos, NetworkSnapshot.Node::place));
		assertEquals(Map.of(P, ChainPlace.NONE, A, new ChainPlace(1, 1), B, new ChainPlace(1, 2), C,
				new ChainPlace(2, 1)), places);
	}

	@Test
	void wiresTakeThePlaceOfTheirFarEnd() {
		NetworkSnapshot snapshot = NetworkSnapshot.of(twoOutputs(), A).orElseThrow();
		Set<ChainPlace> places = snapshot.wires().stream().map(NetworkSnapshot.Wire::place)
				.collect(Collectors.toSet());
		assertEquals(Set.of(new ChainPlace(1, 1), new ChainPlace(1, 2), new ChainPlace(2, 1)), places);
	}

	@Test
	void looseWiresAndPlayerlessSystemsHaveNoPlace() {
		Map<DevicePos, Device> devices = Map.of(A, speaker(), B, speaker());
		CableGraph graph = SavedCables.restore(devices, List.of(link(A, 1, B, 0)));
		NetworkSnapshot snapshot = NetworkSnapshot.of(graph, A).orElseThrow();
		assertTrue(snapshot.devices().stream().allMatch(node -> node.place().equals(ChainPlace.NONE)));
		assertTrue(snapshot.wires().stream().allMatch(wire -> wire.place().equals(ChainPlace.NONE)));
	}

	@Test
	void aLooseWireBehindAPlayerHasNoPlace() {
		LooseCable loose = new LooseCable(new SocketRef(A, 1), Segment.NO_COLOR, List.of(clipAt(3.5, 1.5, 0.5)));
		CableGraph graph = SavedCables.restore(Map.of(P, player(), A, speaker()), List.of(link(P, 0, A, 0)),
				List.of(loose));
		NetworkSnapshot snapshot = NetworkSnapshot.of(graph, A).orElseThrow();
		NetworkSnapshot.Wire hanging = snapshot.wires().stream().filter(NetworkSnapshot.Wire::loose).findFirst()
				.orElseThrow();
		assertEquals(ChainPlace.NONE, hanging.place());
	}
}
