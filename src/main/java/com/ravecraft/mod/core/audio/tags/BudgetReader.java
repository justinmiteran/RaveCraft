package com.ravecraft.mod.core.audio.tags;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Reads from a file counting the bytes actually read against {@link TrackInfoReader#BUDGET}; seeking past a block
 * costs nothing. Also holds what the container readers share: where each stream fact goes and byte helpers.
 */
final class BudgetReader {
	/** Index of the bitrate, in kbit/s, in the stream facts. */
	static final int TECH_KBPS = 0;
	/** Index of the sample rate, in Hz, in the stream facts. */
	static final int TECH_RATE = 1;
	/** Index of the channel count in the stream facts. */
	static final int TECH_CHANNELS = 2;
	/** Bits in a kilobit. */
	static final int BITS_PER_KILOBIT = 1000;

	private final RandomAccessFile f;
	private final long length;
	private long used;

	/**
	 * Starts reading {@code f} with the whole budget.
	 *
	 * @param f the file
	 * @throws IOException when its length cannot be read
	 */
	BudgetReader(RandomAccessFile f) throws IOException {
		this.f = f;
		this.length = f.length();
	}

	/**
	 * The file's length.
	 *
	 * @return its length in bytes
	 */
	long length() {
		return length;
	}

	/**
	 * The {@code n} bytes at {@code at}, or null when they lie past the end or past the budget.
	 *
	 * @param at where they start
	 * @param n how many
	 * @return the bytes, or null
	 * @throws IOException when the file cannot be read
	 */
	byte[] read(long at, long n) throws IOException {
		boolean inFile = at >= 0 && n >= 0 && at + n <= length;
		if (!inFile || used + n > TrackInfoReader.BUDGET) {
			return null;
		}
		byte[] data = new byte[(int) n];
		f.seek(at);
		f.readFully(data);
		used += n;
		return data;
	}

	/**
	 * {@code data} read as little-endian.
	 *
	 * @param data the bytes
	 * @return a little-endian buffer over them
	 */
	static ByteBuffer little(byte[] data) {
		return ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
	}

	/**
	 * Whether {@code data} holds the ASCII text {@code magic} at {@code at}.
	 *
	 * @param data the bytes
	 * @param at where the text should start
	 * @param magic the text
	 * @return true when it is there
	 */
	static boolean hasAt(byte[] data, int at, String magic) {
		if (data.length < at + magic.length()) {
			return false;
		}
		for (int i = 0; i < magic.length(); i++) {
			if (data[at + i] != magic.charAt(i)) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Whether {@code data} starts with the ASCII text {@code prefix}.
	 *
	 * @param data the bytes
	 * @param prefix the text
	 * @return true when it does
	 */
	static boolean startsWith(byte[] data, String prefix) {
		return hasAt(data, 0, prefix);
	}
}
