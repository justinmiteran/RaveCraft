package com.ravecraft.mod.core.audio.stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class InterleavedResamplerTest {
	@Test
	void identityKeepsInterleaving() {
		short[] in = {1, -1, 2, -2, 3, -3};
		assertArrayEquals(in, new InterleavedResampler(48_000, 2).process(in, in.length));
	}

	@Test
	void eachChannelIsResampledOnItsOwn() {
		short[] left = new short[480];
		short[] both = new short[960];
		for (int i = 0; i < 480; i++) {
			left[i] = (short) (i * 10);
			both[2 * i] = left[i];
			both[2 * i + 1] = (short) -left[i];
		}
		short[] mono = new LinearResampler(24_000).process(left, left.length);
		short[] stereo = new InterleavedResampler(24_000, 2).process(both, both.length);
		assertEquals(mono.length * 2, stereo.length);
		for (int i = 0; i < mono.length; i++) {
			assertEquals(mono[i], stereo[2 * i]);
			assertEquals(-mono[i], stereo[2 * i + 1]);
		}
	}
}
