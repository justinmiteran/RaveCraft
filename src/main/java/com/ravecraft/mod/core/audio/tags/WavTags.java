package com.ravecraft.mod.core.audio.tags;

import static com.ravecraft.mod.core.audio.tags.BudgetReader.BITS_PER_KILOBIT;
import static com.ravecraft.mod.core.audio.tags.BudgetReader.TECH_CHANNELS;
import static com.ravecraft.mod.core.audio.tags.BudgetReader.TECH_KBPS;
import static com.ravecraft.mod.core.audio.tags.BudgetReader.TECH_RATE;
import static com.ravecraft.mod.core.audio.tags.BudgetReader.little;
import static com.ravecraft.mod.core.audio.tags.BudgetReader.startsWith;

import com.ravecraft.mod.core.audio.Bytes;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Text tags and stream facts of WAV files: {@code "RIFF"} size {@code "WAVE"}, then chunks of id (4) + size (4) +
 * body, padded to even length. The fmt chunk gives the stream facts, the LIST/INFO chunk the tags. Malformed data
 * stops the walk and keeps what was read.
 */
final class WavTags {
	private static final int BITS_PER_BYTE = 8;
	private static final int YEAR_LENGTH = 4;
	private static final int RIFF_HEADER = 12;
	private static final int CHUNK_HEADER = 8;
	private static final int CHUNK_SIZE_AT = 4;
	private static final int FMT_LENGTH = 16;
	private static final int FMT_CHANNELS_AT = 2;
	private static final int FMT_RATE_AT = 4;
	private static final int FMT_BYTE_RATE_AT = 8;

	private WavTags() {
	}

	/**
	 * Reads a WAV file: the fmt chunk for the stream facts and the LIST/INFO chunk for the tags.
	 *
	 * @param file the WAV file
	 * @param out the tags read so far
	 * @param tech the stream facts, filled in place
	 * @throws IOException when the file cannot be read
	 */
	static void read(RandomAccessFile file, Map<String, String> out, int[] tech) throws IOException {
		BudgetReader r = new BudgetReader(file);
		byte[] head = r.read(0, RIFF_HEADER);
		if (head == null || !startsWith(head, "RIFF")) {
			return;
		}
		Walk walk = new Walk(r, out, tech);
		long pos = RIFF_HEADER;
		while (!walk.done()) {
			byte[] h = r.read(pos, CHUNK_HEADER);
			if (h == null) {
				return;
			}
			String id = new String(h, 0, Bytes.FOUR_CC, StandardCharsets.ISO_8859_1);
			long size = Bytes.u32(little(h), CHUNK_SIZE_AT);
			pos += CHUNK_HEADER;
			long next = pos + size + (size & 1);
			if (!walk.chunk(pos, id, size) || next >= r.length()) {
				return;
			}
			pos = next;
		}
	}

	/** The WAV chunks read so far: the first fmt and the first LIST/INFO, then the walk stops. */
	private static final class Walk {
		private final BudgetReader r;
		private final Map<String, String> out;
		private final int[] tech;
		private boolean fmtSeen;
		private boolean listSeen;

		Walk(BudgetReader r, Map<String, String> out, int[] tech) {
			this.r = r;
			this.out = out;
			this.tech = tech;
		}

		boolean done() {
			return fmtSeen && listSeen;
		}

		/** Reads one chunk body when it is wanted; false when it lies past the end or the budget. */
		boolean chunk(long pos, String id, long size) throws IOException {
			if ("fmt ".equals(id) && size >= FMT_LENGTH && !fmtSeen) {
				return fmtChunk(pos);
			}
			if ("LIST".equals(id) && size >= Bytes.FOUR_CC && !listSeen) {
				return listChunk(pos, size);
			}
			return true;
		}

		private boolean fmtChunk(long pos) throws IOException {
			byte[] body = r.read(pos, FMT_LENGTH);
			if (body == null) {
				return false;
			}
			fmt(little(body));
			fmtSeen = true;
			return true;
		}

		private boolean listChunk(long pos, long size) throws IOException {
			byte[] body = r.read(pos, size);
			if (body == null) {
				return false;
			}
			if (startsWith(body, "INFO")) {
				listInfo(body, out);
				listSeen = true;
			}
			return true;
		}

		private void fmt(ByteBuffer b) {
			tech[TECH_CHANNELS] = Bytes.u16(b, FMT_CHANNELS_AT);
			tech[TECH_RATE] = b.getInt(FMT_RATE_AT);
			tech[TECH_KBPS] = (int) (Bytes.u32(b, FMT_BYTE_RATE_AT) * BITS_PER_BYTE / BITS_PER_KILOBIT);
		}
	}

	/** Reads the INFO sub-chunks of a LIST chunk body that starts with "INFO". */
	private static void listInfo(byte[] body, Map<String, String> out) {
		ByteBuffer b = little(body);
		int at = Bytes.FOUR_CC;
		while (at + CHUNK_HEADER <= body.length) {
			String id = new String(body, at, Bytes.FOUR_CC, StandardCharsets.ISO_8859_1);
			long size = Bytes.u32(b, at + CHUNK_SIZE_AT);
			at += CHUNK_HEADER;
			if (size > body.length - at) {
				return;
			}
			String key = infoKey(id);
			if (key != null && !out.containsKey(key)) {
				String text = riffText(body, at, (int) size);
				if (!text.isEmpty()) {
					out.put(key, Id3Tags.YEAR.equals(key) && text.length() > YEAR_LENGTH
							? text.substring(0, YEAR_LENGTH) : text);
				}
			}
			at += (int) size + (int) (size & 1);
		}
	}

	private static String infoKey(String id) {
		return switch (id) {
			case "INAM" -> Id3Tags.TITLE;
			case "IART" -> Id3Tags.ARTIST;
			case "IPRD" -> Id3Tags.ALBUM;
			case "ICRD" -> Id3Tags.YEAR;
			case "IGNR" -> Id3Tags.GENRE;
			default -> null;
		};
	}

	/** Strict UTF-8, falling back to ISO-8859-1; trailing NULs and spaces are dropped. */
	private static String riffText(byte[] b, int at, int size) {
		String s;
		try {
			s = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
					.onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b, at, size)).toString();
		} catch (CharacterCodingException e) {
			s = new String(b, at, size, StandardCharsets.ISO_8859_1);
		}
		int end = s.length();
		while (end > 0 && (s.charAt(end - 1) == 0 || s.charAt(end - 1) == ' ')) {
			end--;
		}
		return s.substring(0, end);
	}
}
