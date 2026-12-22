package com.ravecraft.mod.core.audio.mix;

import static com.ravecraft.mod.core.audio.mix.MixFeeds.T1;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.aux;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.feed;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.master;
import static com.ravecraft.mod.core.audio.mix.MixRig.BLOCKS;
import static com.ravecraft.mod.core.audio.mix.MixRig.N;
import static com.ravecraft.mod.core.audio.mix.MixRig.ROOM;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.cable.signal.HopOut;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.EqBand;
import com.ravecraft.mod.core.mixer.Limiter;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.OutputProcessing;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TableOutputsTest {
	private static final String OTHER = "other";
	private static final OutputProcessing LIMITED = OutputProcessing.DEFAULT.withLimiter(new Limiter(true, -20, 150));
	private static final BusKey MASTER = new BusKey(T1, HopOut.MASTER_L, 0);

	private final MixRig rig = new MixRig();

	private void treatMaster(OutputProcessing with, Hop... hops) {
		for (Hop hop : hops) {
			rig.settings.put(hop, new HopSettings(VoieSettings.DEFAULT, AuxSettings.DEFAULT,
					MasterSettings.DEFAULT.withProcessing(with)));
		}
	}

	private float[] settle(int... sessions) {
		rig.feedStreams(sessions);
		for (int block = 0; block < BLOCKS; block++) {
			rig.play(block);
		}
		return rig.play(BLOCKS);
	}

	private float other() {
		float[] out = new float[N];
		rig.mix.take(OTHER, BLOCKS, out);
		return out[N - 1];
	}

	@Test
	void twoStreamsAreLimitedAsTheirSum() {
		rig.constant.put(1, 0.25f);
		rig.constant.put(2, 0.25f);
		treatMaster(LIMITED, master(T1, 0), master(T1, 1));
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)), feed(2, master(T1, 1)))));
		assertEquals(0.1, settle(1, 2)[N - 1], 1e-3);
		assertEquals(14, rig.outGauges.get(MASTER).reductionDb(), 0.1);
	}

	@Test
	void theMasterSidesShareTheirLimiter() {
		Hop right = new Hop(T1, 0, 1, false, HopOut.MASTER_R, T1, 0, -1, List.of());
		rig.constant.put(1, 0.5f);
		rig.constant.put(2, 0.05f);
		treatMaster(LIMITED, master(T1, 0), right);
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0))), OTHER, List.of(feed(2, right))));
		assertEquals(0.1, settle(1, 2)[N - 1], 1e-3);
		assertEquals(0.01, other(), 1e-4);
	}

	@Test
	void anAuxHasItsOwnLimiter() {
		VoieSettings sent = VoieSettings.DEFAULT.withSend(0, 0);
		rig.constant.put(1, 0.5f);
		rig.settings.put(aux(T1, 0), new HopSettings(sent, AuxSettings.DEFAULT.withProcessing(LIMITED),
				MasterSettings.DEFAULT));
		rig.set(master(T1, 0), sent);
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, aux(T1, 0))), OTHER, List.of(feed(1, master(T1, 0)))));
		assertEquals(0.1, settle(1)[N - 1], 1e-3);
		assertEquals(0.5, other(), 1e-3);
	}

	@Test
	void theOutputEqualizerActsOnTheSum() {
		rig.constant.put(1, 0.1f);
		treatMaster(OutputProcessing.DEFAULT.withBand(0, EqBand.fresh(0).withGain(6)), master(T1, 0));
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)))));
		assertEquals(0.2, settle(1)[N - 1], 2e-3);
	}

	@Test
	void theLimiterSurvivesARewire() {
		rig.constant.put(1, 0.5f);
		rig.constant.put(2, 0f);
		treatMaster(LIMITED, master(T1, 0), master(T1, 1));
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)))));
		float before = settle(1, 2)[N - 1];
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)), feed(2, master(T1, 1)))));
		float[] after = rig.play(BLOCKS + 1);
		assertEquals(before, after[0], 1e-3);
		assertEquals(before, after[N - 1], 1e-3);
	}
}
