package com.ravecraft.mod.core.audio.mix;

import static com.ravecraft.mod.core.audio.mix.MixFeeds.T1;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.T2;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.aux;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.feed;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.master;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.matrix;
import static com.ravecraft.mod.core.audio.mix.MixRig.BLOCKS;
import static com.ravecraft.mod.core.audio.mix.MixRig.N;
import static com.ravecraft.mod.core.audio.mix.MixRig.ROOM;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import com.ravecraft.mod.core.audio.mix.MixSignal.Feed;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.cable.signal.HopOut;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.Limiter;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MatrixSettings;
import com.ravecraft.mod.core.mixer.OutputProcessing;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TableMatrixTest {
	private static final BusKey MATRIX = new BusKey(T1, HopOut.MATRIX_L, 0);

	private final MixRig rig = new MixRig();

	/** The last sample of a steady 0.5 that reaches the room by {@code feeds}. */
	private float settle(Feed... feeds) {
		rig.constant.put(1, 0.5f);
		rig.constant.put(2, 0.5f);
		rig.mix.wire(Map.of(ROOM, List.of(feeds)));
		rig.feedStreams(1, 2);
		for (int block = 0; block < BLOCKS; block++) {
			rig.play(block);
		}
		return rig.play(BLOCKS)[N - 1];
	}

	@Test
	void aMatrixPlaysWithoutAMasterSpeaker() {
		assertEquals(0.5, settle(feed(1, matrix(T1, 0))), 1e-3);
		assertEquals(0.5, rig.outs.get(MATRIX).peak(), 1e-3);
	}

	@Test
	void aMatrixMixesItsSources() {
		HopSettings sent = new HopSettings(VoieSettings.DEFAULT.withSend(0, 0), AuxSettings.DEFAULT, MasterSettings.DEFAULT);
		rig.settings.put(master(T1, 0), sent);
		rig.settings.put(aux(T1, 0), sent);
		rig.matrices.put(MATRIX, MatrixSettings.DEFAULT.withMaster(-20).withAux(0, 0));
		assertEquals(0.3, settle(feed(1, matrix(T1, 0))), 1e-3);
	}

	@Test
	void aMatrixComesAfterTheLimiter() {
		rig.settings.put(master(T1, 0), new HopSettings(VoieSettings.DEFAULT, AuxSettings.DEFAULT,
				MasterSettings.DEFAULT.withProcessing(OutputProcessing.DEFAULT.withLimiter(new Limiter(true, -20, 150)))));
		assertEquals(0.1, settle(feed(1, matrix(T1, 0))), 1e-3);
	}

	@Test
	void aMatrixIntoAnotherTable() {
		assertEquals(0.5, settle(feed(1, matrix(T1, 0), master(T2, 0))), 1e-3);
	}

	@Test
	void sessionsThatSeeTheTableDifferentlyBothPlay() {
		Hop old = matrix(T1, 0);
		Hop grown = new Hop(T1, 1, 0, false, HopOut.MATRIX_L, T1, 0, -1, List.of(T1, T2));
		assertEquals(1, settle(feed(1, old), feed(2, grown)), 1e-3);
	}

	@Test
	void matricesCabledInALoopStillRender() {
		float played = settle(feed(1, matrix(T1, 0)), feed(2, matrix(T2, 0), matrix(T1, 1)),
				feed(2, matrix(T2, 0)), feed(1, matrix(T1, 0), matrix(T2, 1)));
		assertTrue(Float.isFinite(played));
		assertEquals(2, played, 1e-2);
	}
}
