package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.ravecraft.mod.core.audio.mix.MixSignal.Bus;
import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import com.ravecraft.mod.core.audio.mix.MixSignal.Crossing;
import com.ravecraft.mod.core.audio.mix.MixSignal.Feed;
import com.ravecraft.mod.core.audio.mix.MixSignal.Source;
import com.ravecraft.mod.core.audio.mix.MixSignal.Stream;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.cable.signal.HopOut;
import com.ravecraft.mod.core.cable.signal.RoutedPath;
import com.ravecraft.mod.core.speaker.OutputChannel;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MixSignalTest {
	private static final DevicePos T1 = new DevicePos(0, 0, 0);
	private static final DevicePos T2 = new DevicePos(9, 0, 0);

	private static Hop master(DevicePos table, int voie) {
		return new Hop(table, voie, 0, false, HopOut.MASTER_L, table, 0, -1, List.of());
	}

	private static Feed feed(int session, Hop... hops) {
		return new Feed(session, new RoutedPath(OutputChannel.LEFT, List.of(hops)));
	}

	private static Bus only(List<MixSignal> signals) {
		assertEquals(1, signals.size());
		return assertInstanceOf(Bus.class, signals.getFirst());
	}

	@Test
	void twoPlayersOnOneMasterMakeOneBus() {
		Bus bus = only(MixSignal.of(List.of(feed(1, master(T1, 0)), feed(2, master(T1, 1)))));
		assertEquals(new BusKey(T1, HopOut.MASTER_L, 0), bus.key());
		assertEquals(Set.of(new Crossing(master(T1, 0), new Stream(1, OutputChannel.LEFT)),
				new Crossing(master(T1, 1), new Stream(2, OutputChannel.LEFT))), bus.crossings());
	}

	@Test
	void theSamePathsGiveEqualSignals() {
		Feed one = feed(1, master(T1, 0));
		Feed two = feed(2, master(T1, 1));
		assertEquals(MixSignal.of(List.of(one, two)), MixSignal.of(List.of(two, one)));
	}

	@Test
	void aMasterFeedingASecondTableIsCrossedOnce() {
		Bus last = only(MixSignal.of(List.of(feed(1, master(T1, 0), master(T2, 0)),
				feed(2, master(T1, 1), master(T2, 0)))));
		assertEquals(1, last.crossings().size());
		Bus first = assertInstanceOf(Bus.class, last.crossings().iterator().next().from());
		assertEquals(T1, first.key().block());
		assertEquals(2, first.crossings().size());
	}

	@Test
	void aPathWithoutTableIsAStream() {
		assertEquals(List.of(new Stream(1, OutputChannel.LEFT)), MixSignal.of(List.of(feed(1))));
	}

	@Test
	void aSpeakerFedTwiceByTheSamePathPlaysItTwice() {
		List<MixSignal> signals = MixSignal.of(List.of(feed(1, master(T1, 0)), feed(1, master(T1, 0))));
		assertEquals(2, signals.size());
		assertEquals(signals.getFirst(), signals.getLast());
	}

	@Test
	void aLoopOfTablesGivesSeparateBuses() {
		Bus atOne = only(MixSignal.of(List.of(feed(1, master(T1, 0)), feed(2, master(T2, 0), master(T1, 1)))));
		Bus atTwo = only(MixSignal.of(List.of(feed(2, master(T2, 0)), feed(1, master(T1, 0), master(T2, 1)))));
		Bus oneInsideTwo = atTwo.crossings().stream().map(Crossing::from).filter(Bus.class::isInstance)
				.map(Bus.class::cast).findFirst().orElseThrow();
		assertEquals(atOne.key(), oneInsideTwo.key());
		assertNotEquals(atOne, oneInsideTwo);
	}

	@Test
	void busesListsEveryTableOutputCrossed() {
		Hop aux = new Hop(T2, 0, 0, false, HopOut.AUX, T2, 3, 3, List.of());
		assertEquals(Set.of(new BusKey(T1, HopOut.MASTER_L, 0), new BusKey(T2, HopOut.AUX, 3)),
				MixSignal.buses(List.of(new RoutedPath(OutputChannel.LEFT, List.of(master(T1, 0), aux)))));
	}

	@Test
	void aMatrixIsMadeOfTheTablesOutputs() {
		Bus matrix = only(MixSignal.of(List.of(feed(1, MixFeeds.matrix(T1, 0)), feed(2, MixFeeds.matrix(T1, 1)))));
		Bus speaker = only(MixSignal.of(List.of(feed(1, master(T1, 0)), feed(2, master(T1, 1)))));
		Bus aux = only(MixSignal.of(List.of(feed(1, MixFeeds.aux(T1, 0)), feed(2, MixFeeds.aux(T1, 1)))));
		assertEquals(Set.of(), matrix.crossings());
		assertEquals(Set.of(new Source(-1, speaker), new Source(0, aux)), matrix.sources());
		assertEquals(1, MixSignal.depth(matrix));
	}

	@Test
	void aMatrixMeetsTheStreamsOfItsSources() {
		assertEquals(Set.of(new BusKey(T1, HopOut.MATRIX_L, 0), new BusKey(T1, HopOut.MASTER_L, 0),
				new BusKey(T1, HopOut.AUX, 0)),
				MixSignal.buses(List.of(new RoutedPath(OutputChannel.LEFT, List.of(MixFeeds.matrix(T1, 0))))));
	}

	private static Hop inTable(DevicePos... table) {
		return new Hop(T1, 0, 0, false, HopOut.MASTER_L, T1, 0, -1, List.of(table));
	}

	@Test
	void aLargerTableIsTheSameSignal() {
		assertEquals(MixSignal.of(List.of(feed(1, inTable(T1), master(T2, 0)))),
				MixSignal.of(List.of(feed(1, inTable(T2, T1), master(T2, 0)))));
	}
}
