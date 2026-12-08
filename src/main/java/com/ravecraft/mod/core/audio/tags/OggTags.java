package com.ravecraft.mod.core.audio.tags;

import static com.ravecraft.mod.core.audio.tags.BudgetReader.BITS_PER_KILOBIT;
import static com.ravecraft.mod.core.audio.tags.BudgetReader.TECH_CHANNELS;
import static com.ravecraft.mod.core.audio.tags.BudgetReader.TECH_KBPS;
import static com.ravecraft.mod.core.audio.tags.BudgetReader.TECH_RATE;
import static com.ravecraft.mod.core.audio.tags.BudgetReader.hasAt;
import static com.ravecraft.mod.core.audio.tags.BudgetReader.little;
import static com.ravecraft.mod.core.audio.tags.BudgetReader.startsWith;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Map;

/**
 * Text tags and stream facts of Ogg files: the first packet identifies the codec (Vorbis or Opus) and its stream,
 * the second holds its comments. Malformed data stops the walk and keeps what was read.
 */
final class OggTags {
	// Ogg pages: a 27-byte header ending with the segment count, the lacing values, then the body.
	private static final int PAGE_HEADER = 27;
	private static final int SEGMENTS_AT = 26;
	private static final int FULL_SEGMENT = 255;

	// Vorbis and Opus identification and comment packets.
	private static final int VORBIS_ID_PACKET = 1;
	private static final int VORBIS_COMMENT_PACKET = 3;
	private static final int VORBIS_MAGIC_AT = 1;
	private static final int VORBIS_PACKET_HEADER = 7;
	private static final int VORBIS_ID_MIN = 28;
	private static final int VORBIS_CHANNELS_AT = 11;
	private static final int VORBIS_RATE_AT = 12;
	private static final int VORBIS_NOMINAL_BITRATE_AT = 20;
	private static final int OPUS_HEAD_MIN = 19;
	private static final int OPUS_CHANNELS_AT = 9;
	private static final int OPUS_RATE_AT = 12;
	private static final int OPUS_DEFAULT_RATE = 48000;

	private OggTags() {
	}

	/**
	 * Reads an Ogg file's first two packets: the codec identification, then its comments.
	 *
	 * @param file the Ogg file
	 * @param out the tags read so far
	 * @param tech the stream facts, filled in place
	 * @return the codec name: "Ogg Vorbis", "Ogg Opus" or "Ogg"
	 * @throws IOException when the file cannot be read
	 */
	static String read(RandomAccessFile file, Map<String, String> out, int[] tech) throws IOException {
		Packets packets = new Packets(new BudgetReader(file));
		byte[] identification = packets.next();
		if (identification == null) {
			return "Ogg";
		}
		String codec = identification(identification, tech);
		byte[] tags = packets.next();
		// When the budget or the file ends inside the comment packet, keep the entries before the cut.
		comments(tags != null ? tags : packets.partial(), out);
		return codec;
	}

	/** Fills {@code tech} from a Vorbis or Opus identification packet and returns the codec name. */
	private static String identification(byte[] p, int[] tech) {
		if (p.length >= VORBIS_ID_MIN && p[0] == VORBIS_ID_PACKET && hasAt(p, VORBIS_MAGIC_AT, "vorbis")) {
			ByteBuffer b = little(p);
			tech[TECH_CHANNELS] = Byte.toUnsignedInt(p[VORBIS_CHANNELS_AT]);
			tech[TECH_RATE] = b.getInt(VORBIS_RATE_AT);
			tech[TECH_KBPS] = Math.max(0, b.getInt(VORBIS_NOMINAL_BITRATE_AT)) / BITS_PER_KILOBIT;
			return "Ogg Vorbis";
		}
		if (p.length >= OPUS_HEAD_MIN && startsWith(p, "OpusHead")) {
			tech[TECH_CHANNELS] = Byte.toUnsignedInt(p[OPUS_CHANNELS_AT]);
			int rate = little(p).getInt(OPUS_RATE_AT);
			tech[TECH_RATE] = rate == 0 ? OPUS_DEFAULT_RATE : rate;
			return "Ogg Opus";
		}
		return "Ogg";
	}

	/** Reads the tags of a Vorbis or Opus comment packet; other packets are ignored. */
	private static void comments(byte[] p, Map<String, String> out) {
		int skip;
		if (p.length > VORBIS_PACKET_HEADER && p[0] == VORBIS_COMMENT_PACKET && hasAt(p, VORBIS_MAGIC_AT, "vorbis")) {
			skip = VORBIS_PACKET_HEADER;
		} else if (startsWith(p, "OpusTags")) {
			skip = "OpusTags".length();
		} else {
			return;
		}
		ByteBuffer b = little(p);
		b.position(skip);
		VorbisComments.read(b, out);
	}

	/** Splits Ogg pages into packets, reading a page only when no complete packet is waiting. */
	private static final class Packets {
		private final BudgetReader r;
		private final ArrayDeque<byte[]> ready = new ArrayDeque<>();
		private final ByteArrayOutputStream partial = new ByteArrayOutputStream();
		private long pos;

		Packets(BudgetReader r) {
			this.r = r;
		}

		/** The next complete packet, or null when the pages end, break or exceed the budget. */
		byte[] next() throws IOException {
			while (ready.isEmpty()) {
				if (!readPage()) {
					return null;
				}
			}
			return ready.poll();
		}

		/** The bytes of the packet still incomplete when the pages ended. */
		byte[] partial() {
			return partial.toByteArray();
		}

		/** Reads the next page and splits it; false when it is missing, broken or past the budget. */
		private boolean readPage() throws IOException {
			byte[] h = r.read(pos, PAGE_HEADER);
			if (h == null || !startsWith(h, "OggS")) {
				return false;
			}
			int segments = Byte.toUnsignedInt(h[SEGMENTS_AT]);
			byte[] lacing = r.read(pos + PAGE_HEADER, segments);
			if (lacing == null) {
				return false;
			}
			int bodyLength = 0;
			for (byte l : lacing) {
				bodyLength += Byte.toUnsignedInt(l);
			}
			byte[] body = r.read(pos + PAGE_HEADER + segments, bodyLength);
			if (body == null) {
				return false;
			}
			pos += PAGE_HEADER + segments + bodyLength;
			split(lacing, body);
			return true;
		}

		private void split(byte[] lacing, byte[] body) {
			int at = 0;
			for (byte l : lacing) {
				int n = Byte.toUnsignedInt(l);
				partial.write(body, at, n);
				at += n;
				if (n < FULL_SEGMENT) {
					ready.add(partial.toByteArray());
					partial.reset();
				}
			}
		}
	}
}
