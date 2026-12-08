package com.ravecraft.mod.core.audio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import com.ravecraft.mod.core.speaker.OutputChannel;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.junit.jupiter.api.Test;

class ChannelSplitTest {
	private static byte[] samples(int... values) {
		ByteBuffer buffer = ByteBuffer.allocate(values.length * 2).order(ByteOrder.LITTLE_ENDIAN);
		for (int value : values) {
			buffer.putShort((short) value);
		}
		return buffer.array();
	}

	private static byte[] take(byte[] pcm, int channels, OutputChannel channel) {
		return ChannelSplit.take(pcm, channels, channel);
	}

	@Test
	void takesOneChannelOrTheMean() {
		byte[] stereo = samples(100, -200, 300, 400);
		assertArrayEquals(samples(100, 300), take(stereo, 2, OutputChannel.LEFT));
		assertArrayEquals(samples(-200, 400), take(stereo, 2, OutputChannel.RIGHT));
		assertArrayEquals(samples(-50, 350), take(stereo, 2, OutputChannel.BOTH));
	}

	@Test
	void meanStaysInRange() {
		assertArrayEquals(samples(32767), take(samples(32767, 32767), 2, OutputChannel.BOTH));
		assertArrayEquals(samples(-32768), take(samples(-32768, -32768), 2, OutputChannel.BOTH));
	}

	@Test
	void monoBlockIgnoresTheChannel() {
		assertArrayEquals(samples(7, 9), take(samples(7, 9), 1, OutputChannel.RIGHT));
	}
}
