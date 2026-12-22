package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.cable.signal.HopOut;
import com.ravecraft.mod.core.cable.signal.RoutedPath;
import com.ravecraft.mod.core.speaker.OutputChannel;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PflEntriesTest {
	private static final DevicePos A = new DevicePos(0, 0, 0);
	private static final DevicePos B = new DevicePos(9, 0, 0);
	private static final PflEntries.Voie A0 = new PflEntries.Voie(A, 0);

	private static Hop hop(DevicePos block, int side, boolean mono, HopOut out) {
		return new Hop(block, 0, side, mono, out, block, 0, out == HopOut.AUX ? 0 : -1, List.of());
	}

	private static RoutedPath path(OutputChannel start, Hop... hops) {
		return new RoutedPath(start, List.of(hops));
	}

	@Test
	void nothingSelectedPlaysNothing() {
		assertEquals(List.of(), PflEntries.of(List.of(path(OutputChannel.LEFT, hop(A, 0, false, HopOut.MASTER_L))),
				Set.of()));
	}

	@Test
	void aVoieReachedByThreePathsPlaysOnce() {
		List<RoutedPath> paths = List.of(path(OutputChannel.LEFT, hop(A, 0, false, HopOut.MASTER_L)),
				path(OutputChannel.LEFT, hop(A, 0, false, HopOut.MASTER_R)),
				path(OutputChannel.LEFT, hop(A, 0, false, HopOut.AUX)));
		List<PflEntries.Entry> entries = PflEntries.of(paths, Set.of(A0));
		assertEquals(1, entries.size());
		assertEquals(PflEntries.Ear.LEFT, entries.getFirst().ear());
	}

	@Test
	void bothSidesOfAStereoVoieGoToTheirEar() {
		List<RoutedPath> paths = List.of(path(OutputChannel.LEFT, hop(A, 0, false, HopOut.MASTER_L)),
				path(OutputChannel.RIGHT, hop(A, 1, false, HopOut.MASTER_R)));
		assertEquals(List.of(PflEntries.Ear.LEFT, PflEntries.Ear.RIGHT),
				PflEntries.of(paths, Set.of(A0)).stream().map(PflEntries.Entry::ear).toList());
	}

	@Test
	void monoCopyGoesToBothEars() {
		List<RoutedPath> paths = List.of(path(OutputChannel.LEFT, hop(A, 0, true, HopOut.MASTER_L)),
				path(OutputChannel.LEFT, hop(A, 0, true, HopOut.MASTER_R)));
		List<PflEntries.Entry> entries = PflEntries.of(paths, Set.of(A0));
		assertEquals(1, entries.size());
		assertEquals(PflEntries.Ear.BOTH, entries.getFirst().ear());
	}

	@Test
	void aVoieOfAChainedTableKeepsTheHopsBeforeIt() {
		Hop first = hop(A, 0, false, HopOut.AUX);
		Hop second = hop(B, 0, false, HopOut.MASTER_L);
		List<PflEntries.Entry> entries = PflEntries.of(List.of(path(OutputChannel.LEFT, first, second)),
				Set.of(new PflEntries.Voie(B, 0)));
		assertEquals(List.of(new PflEntries.Entry(OutputChannel.LEFT, List.of(first), second, PflEntries.Ear.LEFT)),
				entries);
	}

	@Test
	void aLargerTableIsTheSameEntry() {
		Set<PflEntries.Voie> both = Set.of(A0, new PflEntries.Voie(B, 0));
		Hop one = new Hop(A, 0, 0, false, HopOut.MASTER_L, A, 0, -1, List.of(A));
		Hop two = new Hop(A, 0, 0, false, HopOut.MASTER_L, A, 0, -1, List.of(B, A));
		Hop last = hop(B, 0, false, HopOut.MASTER_L);
		assertEquals(PflEntries.of(List.of(path(OutputChannel.LEFT, one, last)), both),
				PflEntries.of(List.of(path(OutputChannel.LEFT, two, last)), both));
	}
}
