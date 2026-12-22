package com.ravecraft.mod.core.library;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;

/** An audio format the mod plays, known by the extensions of its files. */
public enum AudioFormat {
	/** PCM in a RIFF container. */
	WAV("WAV", "wav"),
	/** Free Lossless Audio Codec. */
	FLAC("FLAC", "flac"),
	/** MPEG-1 Layer III. */
	MP3("MP3", "mp3"),
	/** Vorbis in an Ogg container, decoded by Minecraft's own stream. */
	OGG("Ogg", "ogg", "oga");

	private final String container;
	private final Set<String> extensions;

	AudioFormat(String container, String... extensions) {
		this.container = container;
		this.extensions = Set.of(extensions);
	}

	/**
	 * The name of its container, as track infos show it.
	 *
	 * @return the container name
	 */
	public String container() {
		return container;
	}

	/**
	 * The format of a file, from its extension.
	 *
	 * @param file the file
	 * @return its format, or nothing when the mod does not play it
	 */
	public static Optional<AudioFormat> of(Path file) {
		String extension = AudioFiles.extension(file);
		return Arrays.stream(values()).filter(format -> format.extensions.contains(extension)).findFirst();
	}
}
