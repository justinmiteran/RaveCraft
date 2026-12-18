package com.ravecraft.mod.core.audio.mix;

import static com.ravecraft.mod.core.audio.mix.MixFeeds.T1;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.T2;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.aux;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.feed;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.master;
import static com.ravecraft.mod.core.audio.mix.MixFeeds.matrix;
import static com.ravecraft.mod.core.audio.mix.MixRig.N;
import static com.ravecraft.mod.core.audio.mix.MixRig.ROOM;
import static com.ravecraft.mod.core.mixer.DbStep.OFF;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import com.ravecraft.mod.core.audio.mix.MixSignal.Feed;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.cable.signal.HopOut;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.EffectSettings;
import com.ravecraft.mod.core.mixer.Limiter;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.OutputProcessing;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The effects of a table: a delay of two blocks, so that what two blocks send comes back alone in the next two. */
class TableEffectsTest {
	private static final EffectSettings DELAY = EffectSettings.fresh(1).withTime(200).withRepeats(0);
	private static final VoieSettings FLAT = VoieSettings.DEFAULT;
	private static final Hop MONO_AUX = new Hop(T1, 0, 0, true, HopOut.AUX, T1, 0, 0, List.of());
	private static final float IN = 0.5f;

	private final MixRig rig = new MixRig();
	private int block;

	private void send(Hop hop, VoieSettings voie, AuxSettings aux, int sendDb) {
		rig.settings.put(hop, new HopSettings(voie, aux, MasterSettings.DEFAULT, List.of(DbStep.OFF, sendDb)));
	}

	/** The second effect of the block is the delay; the first one is returned off. */
	private void returned(Hop hop, int returnDb) {
		rig.returns.put(BusKey.of(hop), List.of(new EffectReturn(T1, 0, EffectSettings.fresh(0), DbStep.OFF),
				new EffectReturn(T1, 1, DELAY, returnDb)));
	}

	private float next(float... levels) {
		for (int i = 0; i < levels.length; i++) {
			rig.constant.put(i + 1, levels[i]);
			rig.feedStreams(i + 1);
		}
		return rig.play(block++)[N - 1];
	}

	/** What comes back of two blocks of some constants, once their dry signal has stopped. */
	private float echo(List<Feed> feeds, float... levels) {
		rig.mix.wire(Map.of(ROOM, feeds));
		next(levels);
		next(levels);
		next(new float[levels.length]);
		return next(new float[levels.length]);
	}

	@Test
	void aDelayComesBackIntoTheMaster() {
		send(master(T1, 0), FLAT.withFader(-6), AuxSettings.DEFAULT, -6);
		returned(master(T1, 0), -6);
		assertEquals(IN * DbStep.amplitude(-18), echo(List.of(feed(1, master(T1, 0))), IN), 1e-5);
	}

	@Test
	void anAuxPlaysAnEffectAlone() {
		send(MONO_AUX, FLAT, AuxSettings.DEFAULT, 0);
		returned(MONO_AUX, 0);
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, MONO_AUX))));
		assertEquals(0, next(IN));
		assertEquals(0, next(IN));
		next(0);
		assertEquals(IN, next(0), 1e-5);
	}

	@Test
	void aStereoVoieSendsHalfOfEachSideToAnAux() {
		send(aux(T1, 0), FLAT, AuxSettings.DEFAULT.withLevel(-6), 0);
		returned(aux(T1, 0), 0);
		assertEquals(IN / 2 * DbStep.amplitude(-6), echo(List.of(feed(1, aux(T1, 0))), IN), 1e-5);
	}

	@Test
	void twoVoiesShareOneEffect() {
		send(master(T1, 0), FLAT, AuxSettings.DEFAULT, 0);
		send(master(T1, 1), FLAT, AuxSettings.DEFAULT, 0);
		returned(master(T1, 0), 0);
		assertEquals(IN, echo(List.of(feed(1, master(T1, 0)), feed(2, master(T1, 1))), IN / 2, IN / 2), 1e-5);
	}

	@Test
	void aMatrixPlaysTheEffectsOfItsSources() {
		send(master(T1, 0), FLAT, AuxSettings.DEFAULT, 0);
		returned(master(T1, 0), 0);
		assertEquals(IN, echo(List.of(feed(1, matrix(T1, 0))), IN), 1e-5);
	}

	@Test
	void theLimiterHoldsTheReturns() {
		send(MONO_AUX, FLAT, AuxSettings.DEFAULT.withProcessing(
				OutputProcessing.DEFAULT.withLimiter(new Limiter(true, -20, 150))), 0);
		returned(MONO_AUX, 0);
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, MONO_AUX))));
		for (int i = 0; i < MixRig.BLOCKS; i++) {
			next(IN);
		}
		assertEquals(0.1, next(IN), 1e-3);
	}

	@Test
	void muteStopsTheSendNotTheTail() {
		send(master(T1, 0), FLAT, AuxSettings.DEFAULT, 0);
		returned(master(T1, 0), 0);
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)))));
		next(IN);
		next(IN);
		send(master(T1, 0), FLAT.withMute(true), AuxSettings.DEFAULT, 0);
		next(IN);
		assertEquals(IN, next(IN), 1e-5);
		next(IN);
		assertEquals(0, next(IN), 1e-5);
	}

	/** The table as the blocks given, left to right, each with a delay, longer in T2 so that no two errors cancel, and what voie 1 sends to each effect. */
	private void table(List<DevicePos> blocks, EffectSettings delay, Integer... sends) {
		Hop hop = master(T1, 0);
		rig.settings.put(hop, new HopSettings(FLAT, AuxSettings.DEFAULT, MasterSettings.DEFAULT, List.of(sends)));
		rig.returns.put(BusKey.of(hop), blocks.stream().flatMap(at -> Stream.of(
				new EffectReturn(at, 0, EffectSettings.fresh(0), 0), new EffectReturn(at, 1, at.equals(T2) ? delay.withTime(delay.timeMs() * 3 / 2) : delay, 0))).toList());
	}

	/** Plays some blocks of a constant: the widest step between two samples next to each other, and the last sample. */
	private float[] steady(int blocks) {
		float widest = 0;
		float last = Float.NaN;
		for (int i = 0; i < blocks; i++) {
			rig.constant.put(1, IN);
			rig.feedStreams(1);
			for (float sample : rig.play(block++)) {
				widest = Float.isNaN(last) ? widest : Math.max(widest, Math.abs(sample - last));
				last = sample;
			}
		}
		return new float[] {widest, last};
	}

	private void wired() {
		rig.mix.wire(Map.of(ROOM, List.of(feed(1, master(T1, 0)))));
	}

	@Test
	void aSendFollowsItsEffectWhenTheTableChangesOnItsLeft() {
		table(List.of(T1), DELAY, OFF, 0);
		wired();
		steady(MixRig.BLOCKS);
		table(List.of(T2, T1), DELAY, OFF, OFF, OFF, 0);
		assertArrayEquals(new float[] {0, 2 * IN}, steady(MixRig.BLOCKS), 1e-5f, "a block on the left");
		table(List.of(T1), DELAY, OFF, 0);
		assertArrayEquals(new float[] {0, 2 * IN}, steady(MixRig.BLOCKS), 1e-5f, "that block broken");
	}

	@Test
	void aNewBlockGetsNothingOfAnOldSend() {
		table(List.of(T2, T1), DELAY, OFF, OFF, OFF, 0);
		wired();
		steady(MixRig.BLOCKS);
		table(List.of(T1), DELAY, OFF, OFF);
		steady(MixRig.BLOCKS);
		table(List.of(T2, T1), DELAY, OFF, OFF, OFF, OFF);
		assertArrayEquals(new float[] {0, IN}, steady(MixRig.BLOCKS), 1e-5f);
	}

	@Test
	void anEffectWhoseBlockBreaksFadesWithoutAClick() {
		EffectSettings shortest = DELAY.withTime(EffectSettings.MIN_TIME);
		table(List.of(T2, T1), shortest, OFF, 0, OFF, OFF);
		wired();
		steady(MixRig.BLOCKS);
		table(List.of(T1), shortest, OFF, OFF);
		assertArrayEquals(new float[] {0, IN}, steady(MixRig.BLOCKS), 1e-3f);
	}
}
