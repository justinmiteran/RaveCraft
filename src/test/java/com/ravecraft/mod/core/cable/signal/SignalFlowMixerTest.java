package com.ravecraft.mod.core.cable.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.CableSystems;
import com.ravecraft.mod.core.cable.graph.GraphFixture;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Mixers face north, so seen from the front their right is -x: the block with the lowest x of a row is the Master. */
class SignalFlowMixerTest {
	private static final DevicePos PLAYER = at(0);
	private static final int MASTER_L = 5;
	private static final int MASTER_R = 6;
	private static final int AUX = 4;
	private static final int MATRIX_L = 7;
	private final CableGraph graph = new CableGraph();
	private final GraphFixture store = new GraphFixture(graph);

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	private void player() {
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
	}

	private void mixer(int x) {
		store.putDevice(at(x), Device.mixer(MixerModel.ANALOG, Facing4.NORTH));
	}

	private void digital(int x) {
		store.putDevice(at(x), Device.mixer(MixerModel.DIGITAL, Facing4.NORTH));
	}

	private void bookshelf(int x) {
		store.putDevice(at(x), Device.speaker(SpeakerKind.BOOKSHELF, Facing4.NORTH));
	}

	private void cable(int x0, int s0, int x1, int s1) {
		store.plugSegment(new Segment(new SocketRef(at(x0), s0), new SocketRef(at(x1), s1), Segment.NO_COLOR));
	}

	private Flow flow() {
		return SignalFlow.from(graph, PLAYER);
	}

	@Test
	void stereoPlayerPassesThroughToTheMaster() {
		player();
		mixer(10);
		store.putDevice(at(2), Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT));
		store.putDevice(at(4), Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH));
		store.putDevice(at(6), Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH));
		cable(0, 0, 10, 0);
		cable(0, 1, 10, 1);
		cable(10, MASTER_L, 2, 0);
		cable(10, MASTER_R, 2, 1);
		cable(2, 2, 4, 0);
		cable(2, 3, 6, 0);
		assertEquals(List.of(at(4)), flow().output(0));
		assertEquals(List.of(at(6)), flow().output(1));
	}

	@Test
	void leftAloneFeedsBothMasterSides() {
		player();
		mixer(10);
		bookshelf(4);
		bookshelf(6);
		cable(0, 0, 10, 0);
		cable(10, MASTER_L, 4, 0);
		cable(10, MASTER_R, 6, 0);
		assertEquals(List.of(at(4), at(6)), flow().output(0));
	}

	@Test
	void inputOnASecondBlockLeavesByTheMaster() {
		player();
		mixer(10);
		mixer(9);
		bookshelf(4);
		cable(0, 0, 10, 0);
		cable(0, 1, 10, 1);
		cable(9, MASTER_L, 4, 0);
		assertEquals(List.of(at(4)), flow().output(0));
	}

	@Test
	void auxCarriesTheSignal() {
		player();
		mixer(10);
		bookshelf(4);
		cable(0, 0, 10, 0);
		cable(10, AUX, 4, 0);
		assertEquals(List.of(at(4)), flow().output(0));
	}

	@Test
	void rightVoieOfTheMasterCarriesNothing() {
		player();
		mixer(10);
		bookshelf(4);
		cable(0, 0, 10, 2);
		cable(10, MASTER_L, 4, 0);
		assertEquals(List.of(), flow().speakers());
	}

	/** Tables of one block in a row, the first at 10, each Master left into the next; the last one feeds {@code at(4)}. */
	private void tablesInARow(int count) {
		bookshelf(4);
		for (int table = 1; table <= count; table++) {
			mixer(table * 10);
			if (table > 1) {
				cable((table - 1) * 10, MASTER_L, table * 10, 0);
			}
		}
		cable(count * 10, MASTER_L, 4, 0);
	}

	@Test
	void theMostTablesAPathCrossesStillSound() {
		player();
		tablesInARow(MixPaths.MAX_HOPS);
		cable(0, 0, 10, 0);
		assertEquals(Mute.NONE, flow().mute(at(4)));
	}

	@Test
	void oneTableTooManySilencesTheSpeaker() {
		player();
		tablesInARow(MixPaths.MAX_HOPS + 1);
		cable(0, 0, 10, 0);
		assertEquals(Mute.TOO_MANY_TABLES, flow().mute(at(4)));
		assertEquals(List.of(), flow().speakers());
	}

	@Test
	void aShorterWayKeepsTheSpeakerSounding() {
		player();
		tablesInARow(MixPaths.MAX_HOPS + 1);
		mixer(51);
		cable(0, 0, 10, 0);
		cable(0, 1, 51, 0);
		assertEquals(Mute.NONE, flow().mute(at(4)));
		assertEquals(List.of(1), MixPaths.of(graph, PLAYER).get(at(4)).stream().map(MixPath::output).toList());
	}

	@Test
	void tableLoopSilencesTheChain() {
		player();
		mixer(11);
		mixer(10);
		mixer(20);
		bookshelf(4);
		cable(0, 0, 11, 0);
		cable(10, MASTER_L, 20, 0);
		cable(20, MASTER_L, 11, 2);
		cable(20, MASTER_R, 4, 0);
		Flow flow = flow();
		assertTrue(flow.loop());
		assertEquals(List.of(), flow.fed());
		assertEquals(Mute.LOOP, flow.mute(at(4)));
	}

	@Test
	void aTableLoopSilencesEveryOutputOfTheTable() {
		player();
		mixer(10);
		bookshelf(4);
		bookshelf(6);
		cable(0, 0, 10, 0);
		cable(10, MASTER_L, 10, 1);
		cable(10, MASTER_R, 4, 0);
		cable(10, AUX, 6, 0);
		Flow flow = flow();
		assertTrue(flow.loop());
		assertEquals(List.of(), flow.fed());
		assertEquals(Mute.LOOP, flow.mute(at(4)));
		assertEquals(Mute.LOOP, flow.mute(at(6)));
	}

	@Test
	void chainedTablesPass() {
		player();
		mixer(10);
		mixer(20);
		bookshelf(4);
		cable(0, 0, 10, 0);
		cable(10, MASTER_L, 20, 0);
		cable(20, MASTER_L, 4, 0);
		Flow flow = flow();
		assertFalse(flow.loop());
		assertEquals(List.of(at(4)), flow.speakers());
	}

	@Test
	void systemFlowMergesEveryPlayer() {
		player();
		DevicePos second = at(1);
		store.putDevice(second, Device.player(Facing4.NORTH, true));
		mixer(10);
		mixer(9);
		bookshelf(4);
		bookshelf(6);
		cable(0, 0, 10, 0);
		cable(1, 0, 10, 2);
		cable(9, MASTER_L, 4, 0);
		cable(9, AUX, 6, 0);
		CableSystems systems = graph.systems();
		assertEquals(List.of(PLAYER, second), systems.players(at(9)).stream().sorted().toList());
		assertEquals(List.of(at(4), at(6)), new Signals(graph).systemFlow(at(9)).speakers());
	}

	@Test
	void digitalTableFeedsItsMasterAndItsAux() {
		player();
		digital(10);
		bookshelf(4);
		bookshelf(6);
		cable(0, 0, 10, 0);
		cable(10, MASTER_L, 4, 0);
		cable(10, AUX, 6, 0);
		assertEquals(List.of(at(4), at(6)), flow().output(0));
	}

	@Test
	void aMatrixCarriesTheSignal() {
		player();
		digital(10);
		bookshelf(4);
		cable(0, 0, 10, 0);
		cable(10, MATRIX_L, 4, 0);
		assertEquals(List.of(at(4)), flow().speakers());
	}

	@Test
	void aMatrixBackThroughAnotherTableIsALoop() {
		player();
		digital(10);
		digital(20);
		cable(0, 0, 10, 0);
		cable(10, MASTER_L, 20, 0);
		cable(20, MATRIX_L, 10, 1);
		assertTrue(flow().loop());
	}

	@Test
	void aMatrixBackIntoItsTableIsALoop() {
		player();
		digital(10);
		cable(0, 0, 10, 0);
		cable(10, MATRIX_L, 10, 1);
		assertTrue(flow().loop());
	}

	@Test
	void aMatrixIntoAnotherTablePasses() {
		player();
		digital(10);
		digital(20);
		bookshelf(4);
		cable(0, 0, 10, 0);
		cable(10, MATRIX_L, 20, 0);
		cable(20, MASTER_L, 4, 0);
		assertFalse(flow().loop());
		assertEquals(List.of(at(4)), flow().speakers());
	}

	@Test
	void digitalAndAnalogSideBySideAreTwoTables() {
		player();
		mixer(10);
		digital(9);
		bookshelf(4);
		cable(0, 0, 10, 0);
		cable(9, MASTER_L, 4, 0);
		assertEquals(List.of(), flow().speakers());
	}
}
