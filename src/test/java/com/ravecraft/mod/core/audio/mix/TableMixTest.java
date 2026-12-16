package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import com.ravecraft.mod.core.audio.mix.MixSignal.Feed;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.Hop;
import com.ravecraft.mod.core.cable.HopOut;
import com.ravecraft.mod.core.cable.RoutedPath;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.Compressor;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.PeakHold;
import com.ravecraft.mod.core.mixer.VoieGauge;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import com.ravecraft.mod.core.mixer.VoieSettings;
import com.ravecraft.mod.core.speaker.OutputChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

class TableMixTest {
	private static final int RATE = 48_000;
	private static final int N = 4_800;
	private static final int BLOCKS = 10;
	private static final float CLOSE = 1e-4f;
	private static final String ROOM = "room";
	private static final DevicePos T1 = new DevicePos(0, 0, 0);
	private static final DevicePos T2 = new DevicePos(9, 0, 0);
	private static final VoieSettings FLAT = VoieSettings.DEFAULT;
	private static final VoieSettings COMPRESSED = FLAT
			.withProcessing(VoieProcessing.DEFAULT.withComp(Compressor.DEFAULT.withOn(true)));

	private final Rig rig = new Rig();

	private static Hop master(DevicePos table, int voie) {
		return new Hop(table, voie, 0, false, HopOut.MASTER_L, table, 0, -1);
	}

	private static Hop aux(DevicePos table, int voie) {
		return new Hop(table, voie, 0, false, HopOut.AUX, table, 0, 0);
	}

	private static Feed feed(int session, Hop... hops) {
		return new Feed(session, new RoutedPath(OutputChannel.LEFT, List.of(hops)));
	}

	/** The streams, levels and settings a mix reads, and the sum in the air of the same paths. */
	private static final class Rig implements TableMix.Input, TableMix.Taps {
		final Map<Integer, MixBus> now = new HashMap<>();
		final Map<Integer, Random> noise = new HashMap<>();
		final Map<Integer, Float> constant = new HashMap<>();
		final Map<Integer, Double> levels = new HashMap<>();
		final Map<Hop, HopSettings> settings = new HashMap<>();
		final Map<BusKey, PeakHold> outs = new HashMap<>();
		final Map<Integer, VoieGauge> gauges = new HashMap<>();
		final TableMix<String> mix = new TableMix<>(RATE, N, this);
		double unit = 1;
		private final Map<Integer, List<AirHop>> air = new HashMap<>();

		@Override
		public MixBus block(int session) {
			return now.get(session);
		}

		@Override
		public double level(int session) {
			return levels.getOrDefault(session, 1.0);
		}

		@Override
		public double unit() {
			return unit;
		}

		@Override
		public HopSettings settings(Hop hop) {
			return settings.get(hop);
		}

		@Override
		public PeakHold voie(Hop hop) {
			return new PeakHold();
		}

		@Override
		public PeakHold out(BusKey bus) {
			return outs.computeIfAbsent(bus, key -> new PeakHold());
		}

		@Override
		public VoieGauge gauge(Hop hop) {
			return gauges.computeIfAbsent(hop.voie(), key -> new VoieGauge());
		}

		/** The next block of some sessions: their constant, else noise, at their level. */
		void feedStreams(int... sessions) {
			for (int session : sessions) {
				Random random = noise.computeIfAbsent(session, Random::new);
				byte[] pcm = new byte[N * 2];
				for (int i = 0; i < N; i++) {
					int s = constant.containsKey(session) ? (int) (constant.get(session) * 32768)
							: random.nextInt(8_000) - 4_000;
					pcm[2 * i] = (byte) s;
					pcm[2 * i + 1] = (byte) (s >> 8);
				}
				MixBus bus = new MixBus(N);
				bus.add(pcm, 1, level(session));
				now.put(session, bus);
			}
		}

		float[] play(long block) {
			mix.render(block, this);
			float[] out = new float[N];
			mix.take(ROOM, block, out);
			return out;
		}

		/** What the paths give one by one, added: how the game played them before they shared a bus. */
		float[] airSum(List<Feed> feeds) {
			float[] sum = new float[N];
			for (int path = 0; path < feeds.size(); path++) {
				Feed feed = feeds.get(path);
				float[] samples = new float[N];
				now.get(feed.session()).take(feed.path().start(), samples);
				List<AirHop> hops = air.computeIfAbsent(path,
						added -> feed.path().hops().stream().map(AirHop::new).toList());
				hops.forEach(hop -> hop.process(samples, settings.getOrDefault(hop.hop, HopSettings.DEFAULT)));
				for (int i = 0; i < N; i++) {
					sum[i] += samples[i];
				}
			}
			return sum;
		}
	}

	/** One crossing of one path, with a reverb of its own. */
	private static final class AirHop {
		final Hop hop;
		final HopChain chain = new HopChain(RATE);
		final GainRamp dry = new GainRamp();
		final GainRamp sent = new GainRamp();
		final MixerReverb reverb = new MixerReverb(RATE, false);

		AirHop(Hop hop) {
			this.hop = hop;
		}

		void process(float[] samples, HopSettings with) {
			chain.filter(samples, N, with.voie());
			float[] send = samples.clone();
			float[] wet = new float[N];
			dry.apply(samples, N, HopGain.of(with.voie(), hop, with.aux(), with.master()));
			if (hop.out() != HopOut.AUX) {
				sent.apply(send, N, HopGain.reverb(with.voie(), hop, with.master()));
				reverb.process(send, wet, N, with.master().reverb());
			}
			for (int i = 0; i < N; i++) {
				samples[i] += wet[i];
			}
		}
	}

	private void assertSumsLikeTheAir(List<Feed> feeds) {
		rig.mix.wire(Map.of(ROOM, feeds));
		for (int block = 0; block < BLOCKS; block++) {
			rig.feedStreams(1, 2);
			assertArrayEquals(rig.airSum(feeds), rig.play(block), CLOSE, "block " + block);
		}
	}

	private void set(Hop hop, VoieSettings voie) {
		rig.settings.put(hop, new HopSettings(voie, AuxSettings.DEFAULT, MasterSettings.DEFAULT));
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
		set(master(T1, 0), FLAT.withLow(6).withHigh(-4).withLowCut(true).withRev(-6).withFader(-3));
		set(master(T1, 1), FLAT.withMid(5).withBalance(4).withRev(0).withGain(3));
		assertSumsLikeTheAir(List.of(feed(1, master(T1, 0)), feed(2, master(T1, 1))));
	}

	@Test
	void anAuxSumsLikeTheAir() {
		VoieSettings sent = FLAT.withSends(List.of(-3)).withFader(-9);
		rig.settings.put(aux(T1, 0), new HopSettings(sent, new AuxSettings(0, true), MasterSettings.DEFAULT));
		rig.settings.put(aux(T1, 1), new HopSettings(sent, new AuxSettings(-2, false), MasterSettings.DEFAULT));
		assertSumsLikeTheAir(List.of(feed(1, aux(T1, 0)), feed(2, aux(T1, 1))));
	}

	@Test
	void twoTablesInARowSumLikeTheAir() {
		set(master(T1, 0), FLAT.withLow(6).withRev(-10));
		set(master(T1, 1), FLAT.withFader(-5));
		set(master(T2, 0), FLAT.withHigh(5).withRev(-8));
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
		set(master(T1, 0), FLAT.withLow(6).withRev(-6));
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
			assertArrayEquals(rig.airSum(feeds), played, CLOSE, "block " + block);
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
		Rig alone = new Rig();
		for (Rig each : List.of(rig, alone)) {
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
		set(master(T1, 0), COMPRESSED);
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)), feed(2, master(T1, 0)))));
		assertEquals(0.1495, settle(1, 2)[N - 1], 0.002);
		assertEquals(10.5, rig.gauges.get(0).reductionDb(), 0.1, "the gauge reads the reduction");
	}

	@Test
	void aLoudLeftSideTurnsTheRightDownToo() {
		Hop right = new Hop(T1, 0, 1, false, HopOut.MASTER_R, T1, 0, -1);
		rig.constant.put(1, 0.5f);
		rig.constant.put(2, 0.05f);
		set(master(T1, 0), COMPRESSED);
		set(right, COMPRESSED);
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
		set(master(T1, 0), COMPRESSED);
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
			set(hop, COMPRESSED);
		}
		rig.mix.wire(Map.of(ROOM, feeds));
		assertEquals(0.2, settle(1, 2)[N - 1], 1e-3, "under the threshold, nothing is turned down nor lost");
	}
}
