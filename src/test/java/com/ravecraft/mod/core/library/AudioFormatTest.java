package com.ravecraft.mod.core.library;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AudioFormatTest {
	@Test
	void eachExtensionGivesItsFormat() {
		assertEquals(Optional.of(AudioFormat.WAV), AudioFormat.of(Path.of("a.wav")));
		assertEquals(Optional.of(AudioFormat.FLAC), AudioFormat.of(Path.of("a.FLAC")));
		assertEquals(Optional.of(AudioFormat.MP3), AudioFormat.of(Path.of("dir", "a.mp3")));
		assertEquals(Optional.of(AudioFormat.OGG), AudioFormat.of(Path.of("a.ogg")));
		assertEquals(Optional.of(AudioFormat.OGG), AudioFormat.of(Path.of("a.oga")));
	}

	@Test
	void otherFilesHaveNoFormat() {
		assertEquals(Optional.empty(), AudioFormat.of(Path.of("a.opus")));
		assertEquals(Optional.empty(), AudioFormat.of(Path.of("mix.m3u")));
		assertEquals(Optional.empty(), AudioFormat.of(Path.of("noext")));
		assertEquals(Optional.empty(), AudioFormat.of(Path.of(".mp3")));
	}
}
