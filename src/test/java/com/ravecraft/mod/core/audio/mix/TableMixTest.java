package com.ravecraft.mod.core.audio.mix;

import static com.ravecraft.mod.core.audio.mix.MixFeeds.T1;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.T2;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.aux;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.feed;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.master;
import static com.ravecraft.mod.core.audio.mix.MixRig.BLOCKS;
import static com.ravecraft.mod.core.audio.mix.MixRig.N;
import static com.ravecraft.mod.core.audio.mix.MixRig.ROOM;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import com.ravecraft.mod.core.audio.mix.MixSignal.Feed;
import com.ravecraft.mod.core.cable.signal.HopOut;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TableMixTest {
	private static final float CLOSE = 1e-4f;
	private static final VoieSettings FLAT = VoieSettings.DEFAULT;

	private final MixRig rig = new MixRig();
	private final AirSum air = new AirSum(rig);

	private void assertSumsLikeTheAir(List<Feed> feeds) {
		rig.mix.wire(Map.of(ROOM, feeds));
		for (int block = 0; block < BLOCKS; block++) {
			rig.feedStreams(1, 2);
			assertArrayEquals(air.of(feeds), rig.play(block), CLOSE, "block " + block);
		}
	}

	private void twoConstantsOnTheMaster(float each) {
		rig.constant.put(1, each);
		rig.constant.put(2, each);
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)), feed(2, master(T1, 1)))));
		rig.feedStreams(1, 2);
		rig.play(0);
		rig.play(1);
	}

	@Test
	void twoStreamsSumLikeTheAir() {
		rig.set(master(T1, 0), FLAT.withLow(6).withHigh(-4).withLowCut(true).withRev(-6).withFader(-3));
		rig.set(master(T1, 1), FLAT.withMid(5).withBalance(4).withRev(0).withGain(3));
		assertSumsLikeTheAir(List.of(feed(1, master(T1, 0)), feed(2, master(T1, 1))));
	}

	@Test
	void anAuxSumsLikeTheAir() {
		VoieSettings sent = FLAT.withSends(List.of(-3)).withFader(-9);
		rig.settings.put(aux(T1, 0), new HopSettings(sent, AuxSettings.DEFAULT, MasterSettings.DEFAULT));
		rig.settings.put(aux(T1, 1), new HopSettings(sent, AuxSettings.DEFAULT.withLevel(-2).withPreFader(false), MasterSettings.DEFAULT));
		assertSumsLikeTheAir(List.of(feed(1, aux(T1, 0)), feed(2, aux(T1, 1))));
	}

	@Test
	void twoTablesInARowSumLikeTheAir() {
		rig.set(master(T1, 0), FLAT.withLow(6).withRev(-10));
		rig.set(master(T1, 1), FLAT.withFader(-5));
		rig.set(master(T2, 0), FLAT.withHigh(5).withRev(-8));
		assertSumsLikeTheAir(List.of(feed(1, master(T1, 0), master(T2, 0)), feed(2, master(T1, 1), master(T2, 0))));
	}

	@Test
	void aLoopSumsLikeTheAir() {
		assertSumsLikeTheAir(List.of(feed(1, master(T1, 0)), feed(2, master(T2, 0), master(T1, 1)),
				feed(2, master(T2, 0)), feed(1, master(T1, 0), master(T2, 1))));
	}

	@Test
	void aPathToldTwiceIsPlayedTwice() {
		assertSumsLikeTheAir(List.of(feed(1, master(T1, 0)), feed(1, master(T1, 0))));
	}

	@Test
	void aBlockTimesItsLevelIsTheSumWhateverThePlayersLevels() {
		rig.set(master(T1, 0), FLAT.withLow(6).withRev(-6));
		List<Feed> feeds = List.of(feed(1, master(T1, 0)), feed(2, master(T1, 1)));
		rig.mix.wire(Map.of(ROOM, feeds));
		double[][] levels = {{0.8, 0.4}, {0.1, 0.05}, {0.1, 3}, {0.5, 0.5}};
		for (int block = 0; block < levels.length; block++) {
			rig.levels.put(1, levels[block][0]);
			rig.levels.put(2, levels[block][1]);
			rig.feedStreams(1, 2);
			float[] played = rig.play(block);
			for (int i = 0; i < N; i++) {
				played[i] *= (float) rig.mix.level(ROOM, block, i);
			}
			assertArrayEquals(air.of(feeds), played, CLOSE, "block " + block);
		}
		assertEquals(3, rig.mix.level(ROOM, 2, N - 1), 1e-9);
		assertEquals(2, rig.mix.streams(ROOM));
	}

	@Test
	void aLevelFallsSlowlySoThatATailNeverClips() {
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)))));
		rig.feedStreams(1);
		rig.play(0);
		rig.levels.put(1, 0.01);
		rig.feedStreams(1);
		rig.play(1);
		assertEquals(0.7, rig.mix.level(ROOM, 1, N - 1), 1e-9);
	}

	@Test
	void aLouderPlayerThatJoinsOrLeavesMakesNoStep() {
		rig.constant.put(1, 0.25f);
		rig.constant.put(2, 0f);
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)), feed(2, master(T1, 1)))));
		double[] louder = {1, 1, 2, 2, 1, 1, 1};
		float last = 0;
		for (int block = 0; block < louder.length; block++) {
			rig.levels.put(2, louder[block]);
			rig.feedStreams(1, 2);
			float[] played = rig.play(block);
			if (block > 1) {
				assertEquals(last, played[0], CLOSE, "block " + block);
			}
			last = played[N - 1];
		}
	}

	@Test
	void theLevelGoesOnIntoTheNextBlock() {
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)))));
		for (int block = 0; block < 2; block++) {
			rig.levels.put(1, block + 1.0);
			rig.feedStreams(1);
			rig.play(block);
		}
		assertEquals(1, rig.mix.level(ROOM, 0, 0), 1e-9);
		assertEquals(rig.mix.level(ROOM, 1, 5), rig.mix.level(ROOM, 0, N + 5), 1e-9);
	}

	@Test
	void allSilentGivesSilence() {
		rig.levels.put(1, 0.0);
		rig.levels.put(2, 0.0);
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)), feed(2, master(T1, 1)))));
		rig.feedStreams(1, 2);
		assertArrayEquals(new float[N], rig.play(0));
	}

	@Test
	void aStreamNotYetThereIsSilent() {
		rig.mix.wire(Map.of(ROOM, List.of(feed(7, master(T1, 0)))));
		assertArrayEquals(new float[N], rig.play(0));
	}

	@Test
	void aNewStreamKeepsTheReverbTail() {
		MixRig alone = new MixRig();
		for (MixRig each : List.of(rig, alone)) {
			each.settings.put(master(T1, 0), new HopSettings(FLAT.withRev(0).withLow(8), AuxSettings.DEFAULT,
					MasterSettings.DEFAULT));
			each.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)))));
			for (int block = 0; block < 5; block++) {
				each.feedStreams(1);
				each.play(block);
			}
			each.constant.put(1, 0f);
			each.constant.put(2, 0f);
			each.feedStreams(1, 2);
		}
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)), feed(2, master(T1, 1)))));
		float[] tail = alone.play(5);
		assertTrue(Peaks.of(tail) > 1e-3f);
		assertArrayEquals(tail, rig.play(5), CLOSE / 10);
	}

	@Test
	void aPathGoneFadesOutOverOneBlock() {
		twoConstantsOnTheMaster(0.25f);
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)))));
		float[] fading = rig.play(2);
		assertEquals(0.5f, fading[0], 1e-3f);
		assertEquals(0.25f, fading[N - 1], 1e-3f);
		assertEquals(0.25f, rig.play(3)[0], 1e-3f);
	}

	@Test
	void aSpeakerMovedToAnotherBusFades() {
		rig.constant.put(1, 0.5f);
		rig.settings.put(aux(T1, 0), new HopSettings(FLAT.withSends(List.of(DbStep.OFF)), AuxSettings.DEFAULT,
				MasterSettings.DEFAULT));
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)))));
		rig.feedStreams(1);
		rig.play(0);
		rig.play(1);
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, aux(T1, 0)))));
		float[] moving = rig.play(2);
		assertEquals(0.5f, moving[0], 1e-3f);
		assertEquals(0f, moving[N - 1], 1e-3f);
	}

	@Test
	void theBlocksKeptSurviveANewWiring() {
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)))));
		rig.feedStreams(1);
		float[] before = rig.play(0);
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0))), "other", List.of(feed(1, aux(T1, 0)))));
		float[] after = new float[N];
		rig.mix.take(ROOM, 0, after);
		assertArrayEquals(before, after);
	}

	@Test
	void aGroupThatReplacesAnotherTakesOverItsBlocks() {
		List<Feed> feeds = List.of(feed(1, master(T1, 0)), feed(2, master(T1, 1)));
		rig.mix.wire(Map.of(ROOM, feeds));
		rig.feedStreams(1, 2);
		float[] heard = rig.play(0);
		rig.mix.wire(Map.of(ROOM, feeds, "bigger", feeds, "other", List.of(feed(1, master(T1, 0)))));
		float[] bigger = new float[N];
		rig.mix.take("bigger", 0, bigger);
		assertArrayEquals(heard, bigger);
		float[] other = new float[N];
		rig.mix.take("other", 0, other);
		assertArrayEquals(new float[N], other);
	}

	@Test
	void theMasterMeterReadsTheSum() {
		rig.unit = 0.5;
		twoConstantsOnTheMaster(0.25f);
		assertEquals(0.25f, rig.outs.get(new BusKey(T1, HopOut.MASTER_L, 0)).peak(), 1e-3f);
	}

	@Test
	void aBlockTooOldIsSilent() {
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)))));
		List<float[]> played = new ArrayList<>();
		for (int block = 0; block < BLOCKS; block++) {
			rig.feedStreams(1);
			played.add(rig.play(block));
		}
		float[] out = new float[N];
		rig.mix.take(ROOM, 1, out);
		assertArrayEquals(new float[N], out);
		rig.mix.take(ROOM, 2, out);
		assertArrayEquals(played.get(2), out);
	}

	@Test
	void aDcaMovesWithoutAClick() {
		assertArrayEquals(lowered(new HopSettings(FLAT.withFader(DbStep.OFF), AuxSettings.DEFAULT, MasterSettings.DEFAULT)),
				lowered(new HopSettings(FLAT, AuxSettings.DEFAULT, MasterSettings.DEFAULT, List.of(DbStep.OFF), 0)), CLOSE);
	}

	/** The block in which a steady voie takes new settings. */
	private static float[] lowered(HopSettings next) {
		MixRig rig = new MixRig();
		rig.constant.put(1, 0.5f);
		rig.set(master(T1, 0), FLAT);
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)))));
		rig.feedStreams(1);
		rig.play(0);
		rig.settings.put(master(T1, 0), next);
		rig.feedStreams(1);
		float[] played = rig.play(1).clone();
		assertTrue(played[0] > 0.4f && played[N - 1] < 0.01f);
		return played;
	}
}
