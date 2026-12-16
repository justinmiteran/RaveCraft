package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.audio.mix.MixSignal.Feed;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.Hop;
import com.ravecraft.mod.core.cable.HopOut;
import com.ravecraft.mod.core.cable.RoutedPath;
import com.ravecraft.mod.core.speaker.OutputChannel;
import java.util.List;

/** Two tables, and the ways through them, for the tests of a mix. */
final class MixFeeds {
	static final DevicePos T1 = new DevicePos(0, 0, 0);
	static final DevicePos T2 = new DevicePos(9, 0, 0);

	private MixFeeds() {
	}

	static Hop master(DevicePos table, int voie) {
		return new Hop(table, voie, 0, false, HopOut.MASTER_L, table, 0, -1, List.of());
	}

	static Hop aux(DevicePos table, int voie) {
		return new Hop(table, voie, 0, false, HopOut.AUX, table, 0, 0, List.of());
	}

	/** A crossing to the left side of the table's own Matrix. */
	static Hop matrix(DevicePos table, int voie) {
		return new Hop(table, voie, 0, false, HopOut.MATRIX_L, table, 0, -1, List.of(table));
	}

	static Feed feed(int session, Hop... hops) {
		return new Feed(session, new RoutedPath(OutputChannel.LEFT, List.of(hops)));
	}
}
