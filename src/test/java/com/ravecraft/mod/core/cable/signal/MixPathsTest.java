package com.ravecraft.mod.core.cable.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.Direction;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.GraphFixture;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Mixers face north, so seen from the front their right is -x: the block with the lowest x of a row is the Master. */
class MixPathsTest {
	private static final DevicePos PLAYER = at(0);
	private static final int MASTER_L = 5;
	private static final int MASTER_R = 6;
	private static final int AUX = 4;
	private final CableGraph graph = new CableGraph();
	private final GraphFixture store = new GraphFixture(graph);

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	private void player(int x) {
		store.putDevice(at(x), Device.player(Facing4.NORTH, true));
	}

	private void mixer(int x) {
		store.putDevice(at(x), Device.mixer(MixerModel.ANALOG, Facing4.NORTH));
	}

	private void bookshelf(int x) {
		store.putDevice(at(x), Device.speaker(SpeakerKind.BOOKSHELF, Facing4.NORTH));
	}

	private void cable(int x0, int s0, int x1, int s1) {
		store.plugSegment(new Segment(new SocketRef(at(x0), s0), new SocketRef(at(x1), s1), Segment.NO_COLOR));
	}

	private Map<DevicePos, List<MixPath>> paths() {
		return MixPaths.of(graph, PLAYER);
	}

	@Test
	void directSpeakerHasOneEmptyPath() {
		player(0);
		bookshelf(4);
		cable(0, 0, 4, 0);
		assertEquals(Map.of(at(4), List.of(new MixPath(0, List.of()))), paths());
	}

	@Test
	void stereoVoieReachesBothMasterSides() {
		player(0);
		mixer(10);
		bookshelf(4);
		bookshelf(6);
		cable(0, 0, 10, 0);
		cable(0, 1, 10, 1);
		cable(10, MASTER_L, 4, 0);
		cable(10, MASTER_R, 6, 0);
		Hop left = new Hop(at(10), 0, 0, false, HopOut.MASTER_L, at(10), 0, -1, List.of(at(10)));
		Hop right = new Hop(at(10), 0, 1, false, HopOut.MASTER_R, at(10), 0, -1, List.of(at(10)));
		assertEquals(List.of(new MixPath(0, List.of(left))), paths().get(at(4)));
		assertEquals(List.of(new MixPath(1, List.of(right))), paths().get(at(6)));
	}

	@Test
	void theRightSideKeepsItsPathWhenTheLeftOneLeadsNowhere() {
		player(0);
		mixer(10);
		bookshelf(6);
		cable(0, 0, 10, 0);
		cable(0, 1, 10, 1);
		cable(10, MASTER_R, 6, 0);
		assertEquals(1, paths().get(at(6)).size());
	}

	/** Digital tables of 8 blocks in a chain, every output of each wired into the next. */
	private void wiredChain(int tables) {
		player(0);
		List<SocketRef> outs = List.of(new SocketRef(PLAYER, 0));
		for (int t = 1; t <= tables; t++) {
			int row = t * 20;
			for (int x = row; x < row + 8; x++) {
				store.putDevice(at(x), Device.mixer(MixerModel.DIGITAL, Facing4.NORTH));
			}
			List<SocketRef> ins = tableSockets(row, Direction.IN);
			for (int i = 0; i < Math.min(outs.size(), ins.size()); i++) {
				store.plugSegment(new Segment(outs.get(i), ins.get(i), Segment.NO_COLOR));
			}
			outs = tableSockets(row, Direction.OUT);
		}
		bookshelf(-4);
		store.plugSegment(new Segment(outs.getFirst(), new SocketRef(at(-4), 0), Segment.NO_COLOR));
	}

	private List<SocketRef> tableSockets(int row, Direction direction) {
		List<SocketRef> sockets = new ArrayList<>();
		for (int x = row; x < row + 8; x++) {
			for (int s = 0; s < MixerModel.DIGITAL.plan().size(); s++) {
				SocketRef socket = new SocketRef(at(x), s);
				if (MixerModel.DIGITAL.plan().role(s).port().direction() == direction && graph.systems().pluggable(socket)) {
					sockets.add(socket);
				}
			}
		}
		return sockets;
	}

	@Test
	void onceItsSpeakersAreFullAWiredChainIsLeft() {
		wiredChain(MixPaths.MAX_HOPS);
		assertEquals(MixPaths.MAX_PER_SPEAKER, paths().get(at(-4)).size());
		assertTrue(MixPaths.steps(graph, PLAYER) < 2_000, "steps: " + MixPaths.steps(graph, PLAYER));
	}

	@Test
	void aChainTooLongIsGivenUp() {
		wiredChain(MixPaths.MAX_HOPS + 1);
		assertEquals(Map.of(), paths());
		assertEquals(MixPaths.MAX_STEPS, MixPaths.steps(graph, PLAYER));
	}

	@Test
	void monoVoieFeedsBothMasters() {
		player(0);
		mixer(10);
		bookshelf(4);
		bookshelf(6);
		cable(0, 0, 10, 0);
		cable(10, MASTER_L, 4, 0);
		cable(10, MASTER_R, 6, 0);
		assertTrue(paths().get(at(4)).getFirst().hops().getFirst().monoCopy());
		assertEquals(HopOut.MASTER_R, paths().get(at(6)).getFirst().hops().getFirst().out());
	}

	@Test
	void twoMonoVoiesBothReachMasterLeft() {
		player(0);
		mixer(10);
		mixer(9);
		bookshelf(4);
		cable(0, 0, 10, 0);
		cable(0, 1, 9, 0);
		cable(9, MASTER_L, 4, 0);
		List<MixPath> found = paths().get(at(4));
		assertEquals(2, found.size());
		assertEquals(List.of(0, 1), found.stream().map(MixPath::output).toList());
	}

	@Test
	void auxCarriesTheSignal() {
		player(0);
		mixer(10);
		bookshelf(4);
		cable(0, 0, 10, 0);
		cable(10, AUX, 4, 0);
		Hop hop = paths().get(at(4)).getFirst().hops().getFirst();
		assertEquals(HopOut.AUX, hop.out());
		assertEquals(0, hop.send());
		assertEquals(0, hop.outSlot());
		assertEquals(Mute.NONE, SignalFlow.from(graph, PLAYER).mute(at(4)));
	}

	@Test
	void secondBlockAuxIsTheSecondSend() {
		player(0);
		mixer(10);
		mixer(9);
		bookshelf(4);
		cable(0, 0, 10, 0);
		cable(9, AUX, 4, 0);
		Hop hop = paths().get(at(4)).getFirst().hops().getFirst();
		assertEquals(1, hop.send());
		assertEquals(at(9), hop.outBlock());
	}

	@Test
	void chainedTablesStackHops() {
		player(0);
		mixer(10);
		mixer(20);
		bookshelf(4);
		cable(0, 0, 10, 0);
		cable(10, AUX, 20, 0);
		cable(20, MASTER_L, 4, 0);
		assertEquals(2, paths().get(at(4)).getFirst().hops().size());
	}

	/** An amplifier on the player's right output, its output A plugged into {@code socket} of a device. */
	private void amplifiedRightInto(int x, int socket) {
		store.putDevice(at(2), Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT));
		cable(0, 1, 2, 0);
		cable(2, 2, x, socket);
	}

	@Test
	void anAmplifiedSignalStopsAtATable() {
		player(0);
		mixer(10);
		mixer(9);
		bookshelf(4);
		cable(0, 0, 10, 0);
		amplifiedRightInto(9, 0);
		cable(9, MASTER_L, 4, 0);
		assertEquals(List.of(0), paths().get(at(4)).stream().map(MixPath::output).toList());
	}

	@Test
	void anAmplifiedSignalStopsAtAnotherAmplifier() {
		player(0);
		store.putDevice(at(6), Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT));
		store.putDevice(at(4), Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH));
		amplifiedRightInto(6, 0);
		cable(6, 2, 4, 0);
		assertEquals(Map.of(), paths());
	}

	/** Four two-block tables in a row, each output of one feeding a voie of the next: 27 paths reach {@code speaker}. */
	private void manyPathsTo(int speaker) {
		player(0);
		for (int base = 100; base <= 130; base += 10) {
			mixer(base);
			mixer(base - 1);
		}
		cable(0, 0, 100, 0);
		for (int base = 100; base < 130; base += 10) {
			cable(base - 1, MASTER_L, base + 10, 0);
			cable(base - 1, MASTER_R, base + 10, 2);
			cable(base, AUX, base + 9, 0);
		}
		cable(129, MASTER_L, speaker, 0);
	}

	@Test
	void pathsAreCappedPerSpeaker() {
		bookshelf(4);
		manyPathsTo(4);
		assertEquals(MixPaths.MAX_PER_SPEAKER, paths().get(at(4)).size());
	}

	@Test
	void aSpeakerAfterAFullOneIsFullToo() {
		bookshelf(4);
		bookshelf(6);
		manyPathsTo(4);
		cable(4, 1, 6, 0);
		Map<DevicePos, List<MixPath>> paths = paths();
		assertEquals(MixPaths.MAX_PER_SPEAKER, paths.get(at(6)).size());
		assertEquals(paths.get(at(4)), paths.get(at(6)));
	}

	private static final int MATRIX_L = 7;

	/** A stereo player into a digital table of two blocks, a speaker on the left side of the first one's Matrix. */
	private void matrixSpeaker() {
		player(0);
		store.putDevice(at(10), Device.mixer(MixerModel.DIGITAL, Facing4.NORTH));
		store.putDevice(at(9), Device.mixer(MixerModel.DIGITAL, Facing4.NORTH));
		bookshelf(4);
		cable(0, 0, 10, 0);
		cable(0, 1, 10, 1);
		cable(10, MATRIX_L, 4, 0);
	}

	@Test
	void aMatrixTakesOnePathPerInput() {
		matrixSpeaker();
		List<DevicePos> table = List.of(at(10), at(9));
		assertEquals(List.of(
				new MixPath(0, List.of(new Hop(at(10), 0, 0, false, HopOut.MATRIX_L, at(10), 0, -1, table))),
				new MixPath(1, List.of(new Hop(at(10), 0, 1, false, HopOut.MATRIX_L, at(10), 0, -1, table)))),
				paths().get(at(4)));
	}

	@Test
	void theTapsAreThePathsOfTheOtherOutputs() {
		matrixSpeaker();
		bookshelf(5);
		bookshelf(6);
		bookshelf(7);
		cable(9, MASTER_L, 5, 0);
		cable(10, AUX, 6, 0);
		cable(9, AUX, 7, 0);
		Set<Hop> taps = new HashSet<>();
		paths().get(at(4)).forEach(path -> taps.addAll(path.hops().getFirst().taps()));
		Set<Hop> others = new HashSet<>();
		List.of(5, 6, 7).forEach(x -> paths().get(at(x)).forEach(path -> others.add(path.hops().getFirst().bare())));
		assertEquals(others, taps);
	}

	@Test
	void everyOutputKnowsItsTable() {
		matrixSpeaker();
		bookshelf(5);
		bookshelf(6);
		cable(9, MASTER_L, 5, 0);
		cable(10, AUX, 6, 0);
		for (int x : List.of(4, 5, 6)) {
			assertEquals(List.of(at(10), at(9)), paths().get(at(x)).getFirst().hops().getFirst().table());
		}
	}
}
