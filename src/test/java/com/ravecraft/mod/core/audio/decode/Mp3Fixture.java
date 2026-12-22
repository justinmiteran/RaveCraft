package com.ravecraft.mod.core.audio.decode;

import java.io.ByteArrayOutputStream;

/**
 * Writes real MP3 frames holding a steady tone, so the decoder is tested without an encoder nor a copyrighted file:
 * MPEG-1 Layer III, 128 kbit/s, 44.1 kHz, stereo, each granule with one frequency line on.
 */
final class Mp3Fixture {
	static final int FRAME_SAMPLES = 1152;
	/** 144 * 128 000 / 44 100, without padding. */
	static final int FRAME_BYTES = 417;
	/** The frequency line on: about {@code (LINE + 0.5) * 44 100 / 1152} Hz. */
	static final int LINE = 22;
	private static final int HEADER = 0xFFFB9000;
	private static final int GLOBAL_GAIN = 204;

	private final byte[] frame = new byte[FRAME_BYTES];
	private int bit;

	private Mp3Fixture() {
	}

	static byte[] tone(int frames) {
		byte[] frame = new Mp3Fixture().write();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		for (int i = 0; i < frames; i++) {
			out.writeBytes(frame);
		}
		return out.toByteArray();
	}

	private byte[] write() {
		put(HEADER >>> 16, 16);
		put(HEADER & 0xFFFF, 16);
		// Side information: no bit reservoir, private bits, no shared scale factors.
		put(0, 9 + 3 + 8);
		int pairs = LINE / 2 + 1;
		// Huffman table 1: the pair (0, 0) is "1", the pair (1, 0) is "01" then its sign.
		int length = pairs - 1 + 3;
		for (int granule = 0; granule < 4; granule++) {
			put(length, 12);
			put(pairs, 9);
			put(GLOBAL_GAIN, 8);
			put(0, 4 + 1);
			put(1, 5);
			put(1, 5);
			put(1, 5);
			put(0, 4 + 3 + 3);
		}
		for (int granule = 0; granule < 4; granule++) {
			for (int pair = 0; pair < pairs - 1; pair++) {
				put(1, 1);
			}
			put(0b010, 3);
		}
		return frame;
	}

	private void put(int value, int bits) {
		for (int i = bits - 1; i >= 0; i--) {
			frame[bit / 8] |= (byte) ((value >> i & 1) << 7 - bit % 8);
			bit++;
		}
	}
}
