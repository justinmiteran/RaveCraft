package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.mixer.EffectKind;
import com.ravecraft.mod.core.mixer.EffectSettings;
import java.util.List;
import org.junit.jupiter.api.Test;

class EffectRackTest {
	private static final int RATE = 48_000;
	private static final int N = 4_800;
	private static final DevicePos A = new DevicePos(0, 0, 0);
	private static final DevicePos B = new DevicePos(1, 0, 0);
	private static final EffectSettings DELAY = EffectSettings.fresh(1).withTime(100).withRepeats(80);
	private static final EffectReturn ECHO = new EffectReturn(A, 1, DELAY, 0);

	private final EffectRack rack = new EffectRack(RATE, N, false);
	private int played;
	private float last;

	private static float[] play(EffectRack on, List<EffectReturn> returns, int effect, float[] in) {
		on.begin(returns);
		if (in != null) {
			System.arraycopy(in, 0, on.send(effect), 0, N);
		}
		float[] sum = new float[N];
		on.addTo(sum);
		return sum;
	}

	/** The next block of a 100 Hz sine of 0.5. */
	private float[] sine() {
		float[] in = new float[N];
		for (int i = 0; i < N; i++) {
			in[i] = (float) (0.5 * Math.sin(2 * Math.PI * 100 * played++ / RATE));
		}
		return in;
	}

	private void assertNoClick(float[] block) {
		for (float sample : block) {
			assertTrue(Math.abs(sample - last) < 0.02, "a click: " + last + " then " + sample);
			last = sample;
		}
	}

	@Test
	void aTailFollowsItsEffect() {
		EffectRack still = new EffectRack(RATE, N, false);
		float[] in = sine();
		assertArrayEquals(play(still, List.of(ECHO), 0, in), play(rack, List.of(ECHO), 0, in));
		List<EffectReturn> moved = List.of(new EffectReturn(B, 0, EffectSettings.fresh(0), 0),
				new EffectReturn(B, 1, DELAY, 0), ECHO);
		for (int block = 0; block < 4; block++) {
			float[] tail = play(still, List.of(ECHO), 0, null);
			assertTrue(Peaks.of(tail) > 0.1);
			assertArrayEquals(tail, play(rack, moved, 2, null));
		}
	}

	@Test
	void aNewKindFadesTheOldOne() {
		List<EffectReturn> reverb = List.of(new EffectReturn(A, 1, DELAY.withKind(EffectKind.REVERB), 0));
		EffectReturn single = new EffectReturn(A, 1, DELAY.withRepeats(0), 0);
		for (int block = 0; block < 4; block++) {
			assertNoClick(play(rack, List.of(single), 0, sine()));
		}
		assertNoClick(play(rack, reverb, 0, sine()));
		assertNoClick(play(rack, reverb, 0, sine()));
		for (int block = 0; block < 4; block++) {
			assertNoClick(play(rack, List.of(single), 0, sine()));
		}
	}

	@Test
	void theOldKindIsForgotten() {
		play(rack, List.of(ECHO), 0, sine());
		List<EffectReturn> reverb = List.of(new EffectReturn(A, 1, DELAY.withKind(EffectKind.REVERB), 0));
		for (int block = 0; block < 60; block++) {
			play(rack, reverb, 0, null);
		}
		assertEquals(0, Peaks.of(play(rack, List.of(ECHO), 0, null)), 1e-6);
		assertEquals(0, Peaks.of(play(rack, List.of(ECHO), 0, null)), 1e-6);
	}

	@Test
	void aGoneEffectFadesOut() {
		play(rack, List.of(ECHO), 0, sine());
		float[] fading = play(rack, List.of(), 0, null);
		assertTrue(Peaks.of(fading) > 0.1);
		assertEquals(0, fading[N - 1], 1e-3);
		assertArrayEquals(new float[N], play(rack, List.of(), 0, null));
	}

	@Test
	void unreadReturnsKeepTheLast() {
		play(rack, List.of(ECHO), 0, sine());
		assertTrue(Peaks.of(play(rack, null, 0, null)) > 0.1);
		assertEquals(1, rack.playing().size());
	}

	@Test
	void aSilentEffectSleepsThenWakesClean() {
		List<EffectReturn> room = List.of(new EffectReturn(A, 0, EffectSettings.fresh(0), 0));
		play(rack, room, 0, sine());
		for (int block = 0; block < 50; block++) {
			play(rack, room, 0, null);
		}
		assertEquals(1, rack.playing().size());
		EffectRack fresh = new EffectRack(RATE, N, false);
		float[] in = sine();
		for (int block = 0; block < 3; block++) {
			assertArrayEquals(play(fresh, room, 0, in), play(rack, room, 0, in));
		}
	}
}
