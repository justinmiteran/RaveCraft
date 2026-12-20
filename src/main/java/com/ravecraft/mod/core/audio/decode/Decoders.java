package com.ravecraft.mod.core.audio.decode;

import com.ravecraft.mod.core.library.AudioFormat;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;

/** Picks the decoder for a file from its format. */
public final class Decoders {
	private Decoders() {
	}

	/**
	 * Opens a decoder for {@code file}. OGG returns an empty optional: the client decodes it with Minecraft's own
	 * Vorbis stream.
	 *
	 * @param file the audio file
	 * @return the decoder, or empty for OGG
	 * @throws IOException if the file cannot be read or its extension is not an audio format
	 */
	public static Optional<PcmDecoder> open(Path file) throws IOException {
		AudioFormat format = AudioFormat.of(file).orElseThrow(() -> new IOException("Not an audio file: " + file.getFileName()));
		return switch (format) {
			case WAV -> Optional.of(new WavDecoder(file));
			case FLAC -> Optional.of(new FlacDecoder(file));
			case MP3 -> Optional.of(new Mp3Decoder(file));
			case OGG -> Optional.empty();
		};
	}
}
