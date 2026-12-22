package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ravecraft.mod.core.speaker.OutputChannel;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;
import org.junit.jupiter.api.Test;

class MixBusTest {
	private static final float SCALE = 32768f;
	private static final float STEP = 1 / SCALE;

	/** Interleaved 16-bit little-endian PCM of these samples. */
	private static byte[] pcm(int... samples) {
		ByteBuffer buffer = ByteBuffer.allocate(samples.length * 2).order(ByteOrder.LITTLE_ENDIAN);
		for (int sample : samples) {
			buffer.putShort((short) sample);
		}
		return buffer.array();
	}

	private static float[] scaled(int... samples) {
		float[] out = new float[samples.length];
		for (int i = 0; i < samples.length; i++) {
			out[i] = samples[i] / SCALE;
		}
		return out;
	}

	private static float[] take(MixBus bus, OutputChannel channel) {
		float[] out = new float[bus.frames()];
		bus.take(channel, out);
		return out;
	}

	@Test
	void stereoBlockTakesEachSide() {
		MixBus bus = new MixBus(4);
		bus.add(pcm(1000, -2000, 3000, 4000), 2, 1);
		assertEquals(2, bus.frames());
		assertArrayEquals(scaled(1000, 3000), take(bus, OutputChannel.LEFT));
		assertArrayEquals(scaled(-2000, 4000), take(bus, OutputChannel.RIGHT));
	}

	@Test
	void monoBlockFeedsBothSides() {
		MixBus bus = new MixBus(4);
		bus.add(pcm(1000, -500), 1, 1);
		for (OutputChannel channel : OutputChannel.values()) {
			assertArrayEquals(scaled(1000, -500), take(bus, channel), channel.name());
		}
	}

	@Test
	void bothIsTheMeanOfTheSides() {
		MixBus bus = new MixBus(4);
		bus.add(pcm(1000, 3000), 2, 1);
		assertArrayEquals(scaled(2000), take(bus, OutputChannel.BOTH));
	}

	@Test
	void blocksAddWithTheirGain() {
		MixBus bus = new MixBus(4);
		bus.add(pcm(1000, 1000), 2, 1);
		bus.add(pcm(1000, 1000), 2, 0.5);
		assertArrayEquals(scaled(1500), take(bus, OutputChannel.LEFT));
	}

	@Test
	void clearSilencesFramesNotAdded() {
		MixBus bus = new MixBus(4);
		bus.add(pcm(1, 1, 2, 2, 3, 3, 4, 4), 2, 1);
		bus.clear();
		assertEquals(0, bus.frames());
		bus.add(pcm(7, 7, 8, 8), 2, 1);
		assertEquals(2, bus.frames());
		assertArrayEquals(scaled(7, 8), take(bus, OutputChannel.LEFT));
	}

	@Test
	void fullScaleStaysInRange() {
		MixBus bus = new MixBus(1);
		bus.add(pcm(-32768, 32767), 2, 1);
		assertArrayEquals(new float[] {-1f}, take(bus, OutputChannel.LEFT));
		assertArrayEquals(scaled(32767), take(bus, OutputChannel.RIGHT));
	}

	@Test
	void rejectsMoreThanTwoChannels() {
		MixBus bus = new MixBus(4);
		assertThrows(IllegalArgumentException.class, () -> bus.add(new byte[12], 3, 1));
	}

	@Test
	void rejectsMoreFramesThanItHolds() {
		MixBus bus = new MixBus(1);
		assertThrows(IllegalArgumentException.class, () -> bus.add(pcm(1, 1, 2, 2), 2, 1));
	}

	@Test
	void matchesTheOldChannelPick() {
		int frames = 480;
		int[] samples = new int[frames * 2];
		Random random = new Random(42);
		for (int i = 0; i < samples.length; i++) {
			samples[i] = random.nextInt(Short.MIN_VALUE, Short.MAX_VALUE + 1);
		}
		MixBus bus = new MixBus(frames);
		bus.add(pcm(samples), 2, 1);
		float[] left = take(bus, OutputChannel.LEFT);
		float[] right = take(bus, OutputChannel.RIGHT);
		float[] both = take(bus, OutputChannel.BOTH);
		for (int i = 0; i < frames; i++) {
			int l = samples[2 * i];
			int r = samples[2 * i + 1];
			assertEquals(l / SCALE, left[i], STEP);
			assertEquals(r / SCALE, right[i], STEP);
			// The old path took the integer mean, truncated toward zero.
			assertEquals((l + r) / 2 / SCALE, both[i], STEP);
		}
	}

	@Test
	void addRampsAcrossTheBlock() {
		MixBus bus = new MixBus(3);
		bus.add(pcm(16384, 16384, 16384), 1, 0, 1);
		assertArrayEquals(new float[] {0, 0.25f, 0.5f}, take(bus, OutputChannel.LEFT), STEP);
	}
}
