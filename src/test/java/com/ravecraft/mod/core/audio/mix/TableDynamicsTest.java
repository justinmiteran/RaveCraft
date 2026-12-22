package com.ravecraft.mod.core.audio.mix;

import static com.ravecraft.mod.core.audio.mix.MixFeeds.T1;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.T2;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.feed;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.master;
import static com.ravecraft.mod.core.audio.mix.MixRig.BLOCKS;
import static com.ravecraft.mod.core.audio.mix.MixRig.N;
import static com.ravecraft.mod.core.audio.mix.MixRig.ROOM;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.audio.mix.MixSignal.Feed;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.cable.signal.HopOut;
import com.ravecraft.mod.core.mixer.Compressor;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TableDynamicsTest {
	private static final VoieSettings COMPRESSED = VoieSettings.DEFAULT
			.withProcessing(VoieProcessing.DEFAULT.withComp(Compressor.DEFAULT.withOn(true)));

	private final MixRig rig = new MixRig();

	/** Plays blocks until the compressor is steady, and gives the last one. */
	private float[] settle(int... sessions) {
		rig.feedStreams(sessions);
		for (int block = 0; block < 2 * BLOCKS; block++) {
			rig.play(block);
		}
		return rig.play(2 * BLOCKS);
	}

	@Test
	void twoStreamsOnAVoieCompressAsTheirSum() {
		rig.constant.put(1, 0.25f);
		rig.constant.put(2, 0.25f);
		rig.set(master(T1, 0), COMPRESSED);
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)), feed(2, master(T1, 0)))));
		assertEquals(0.1495, settle(1, 2)[N - 1], 0.002);
		assertEquals(10.5, rig.gauges.get(0).reductionDb(), 0.1, "the gauge reads the reduction");
	}

	@Test
	void aLoudLeftSideTurnsTheRightDownToo() {
		Hop right = new Hop(T1, 0, 1, false, HopOut.MASTER_R, T1, 0, -1, List.of());
		rig.constant.put(1, 0.5f);
		rig.constant.put(2, 0.05f);
		rig.set(master(T1, 0), COMPRESSED);
		rig.set(right, COMPRESSED);
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0))), "right", List.of(feed(2, right))));
		float left = settle(1, 2)[N - 1];
		float[] other = new float[N];
		rig.mix.take("right", 2 * BLOCKS, other);
		assertEquals(0.1495, left, 0.002);
		assertEquals(left / 10, other[N - 1], left / 1000);
	}

	@Test
	void theCompressorSurvivesARewire() {
		rig.constant.put(1, 0.5f);
		rig.constant.put(2, 0f);
		rig.set(master(T1, 0), COMPRESSED);
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)))));
		float before = settle(1, 2)[N - 1];
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)), feed(2, master(T1, 1)))));
		float[] after = rig.play(2 * BLOCKS + 1);
		assertEquals(before, after[0], 1e-3);
		assertEquals(before, after[N - 1], 1e-3);
	}

	@Test
	void aCompressedLoopKeepsEverySound() {
		rig.constant.put(1, 0.05f);
		rig.constant.put(2, 0.05f);
		List<Feed> feeds = List.of(feed(1, master(T1, 0)), feed(2, master(T2, 0), master(T1, 1)),
				feed(2, master(T2, 0)), feed(1, master(T1, 0), master(T2, 1)));
		for (Hop hop : List.of(master(T1, 0), master(T1, 1), master(T2, 0), master(T2, 1))) {
			rig.set(hop, COMPRESSED);
		}
		rig.mix.wire(Map.of(ROOM, feeds));
		assertEquals(0.2, settle(1, 2)[N - 1], 1e-3, "under the threshold, nothing is turned down nor lost");
	}
}
