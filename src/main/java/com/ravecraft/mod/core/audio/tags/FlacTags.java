package com.ravecraft.mod.core.audio.tags;

import static com.ravecraft.mod.core.audio.tags.BudgetReader.BITS_PER_KILOBIT;
import static com.ravecraft.mod.core.audio.tags.BudgetReader.TECH_CHANNELS;
import static com.ravecraft.mod.core.audio.tags.BudgetReader.TECH_KBPS;
import static com.ravecraft.mod.core.audio.tags.BudgetReader.TECH_RATE;

import com.ravecraft.mod.core.audio.Bytes;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.util.Map;

/**
 * Text tags and stream facts of FLAC files: {@code "fLaC"}, then metadata blocks of a 4-byte header (last flag,
 * type, 24-bit length) and a body. STREAMINFO gives the stream facts, VORBIS_COMMENT the tags. Malformed data stops
 * the walk and keeps what was read.
 */
final class FlacTags {
	private static final int BLOCK_HEADER = 4;
	private static final int LAST_FLAG = 0x80;
	private static final int TYPE_MASK = 0x7F;
	private static final long LENGTH_MASK = 0xFFFFFF;
	private static final int STREAMINFO = 0;
	private static final int VORBIS_COMMENT = 4;
	private static final int STREAMINFO_MIN = 18;
	private static final int PACKED_AT = 10;
	private static final int RATE_SHIFT = 44;
	private static final int CHANNELS_SHIFT = 41;
	private static final int CHANNELS_MASK = 7;
	private static final int BITS_SHIFT = 36;
	private static final int BITS_MASK = 31;

	private FlacTags() {
	}

	/**
	 * Reads a FLAC file: STREAMINFO for the stream facts and VORBIS_COMMENT for the tags.
	 *
	 * @param file the FLAC file
	 * @param out the tags read so far
	 * @param tech the stream facts, filled in place
	 * @throws IOException when the file cannot be read
	 */
	static void read(RandomAccessFile file, Map<String, String> out, int[] tech) throws IOException {
		BudgetReader r = new BudgetReader(file);
		byte[] marker = r.read(0, Bytes.FOUR_CC);
		if (marker == null || !BudgetReader.startsWith(marker, "fLaC")) {
			return;
		}
		long pos = Bytes.FOUR_CC;
		while (true) {
			byte[] h = r.read(pos, BLOCK_HEADER);
			if (h == null) {
				return;
			}
			int type = h[0] & TYPE_MASK;
			long len = Integer.toUnsignedLong(ByteBuffer.wrap(h).getInt()) & LENGTH_MASK;
			pos += BLOCK_HEADER;
			if (!block(r, pos, type, len, out, tech)) {
				return;
			}
			boolean last = (h[0] & LAST_FLAG) != 0;
			if (last || pos + len > r.length()) {
				return;
			}
			pos += len;
		}
	}

	/** Reads one metadata block body; false when it lies past the end or the budget. */
	private static boolean block(BudgetReader r, long pos, int type, long len, Map<String, String> out, int[] tech)
			throws IOException {
		if (type != STREAMINFO && type != VORBIS_COMMENT) {
			return true;
		}
		byte[] body = r.read(pos, len);
		if (body == null) {
			return false;
		}
		if (type == VORBIS_COMMENT) {
			VorbisComments.read(BudgetReader.little(body), out);
		} else if (len >= STREAMINFO_MIN) {
			streamInfo(ByteBuffer.wrap(body).getLong(PACKED_AT), tech);
		}
		return true;
	}

	private static void streamInfo(long packed, int[] tech) {
		int rate = (int) (packed >>> RATE_SHIFT);
		int channels = (int) (packed >>> CHANNELS_SHIFT & CHANNELS_MASK) + 1;
		int bits = (int) (packed >>> BITS_SHIFT & BITS_MASK) + 1;
		tech[TECH_KBPS] = (int) ((long) rate * bits * channels / BITS_PER_KILOBIT);
		tech[TECH_RATE] = rate;
		tech[TECH_CHANNELS] = channels;
	}
}
