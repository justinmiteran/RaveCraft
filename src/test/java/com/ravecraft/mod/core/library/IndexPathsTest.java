package com.ravecraft.mod.core.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class IndexPathsTest {
	private static final Path ROOT = Path.of("").toAbsolutePath().getRoot();

	private static List<String> parts(String... names) {
		return IndexPaths.parts(ROOT.resolve(Path.of("", names)));
	}

	@Test
	void partsIgnoreCase() {
		assertEquals(parts("music", "a.ogg"), parts("Music", "A.ogg"));
	}

	@Test
	void aTrackIsUnderEachFolderAboveIt() {
		assertTrue(IndexPaths.isUnder(parts("music", "sub", "a.ogg"), parts("music")));
		assertTrue(IndexPaths.isUnder(parts("music", "a.ogg"), parts("Music")));
		assertFalse(IndexPaths.isUnder(parts("music"), parts("music")));
		assertFalse(IndexPaths.isUnder(parts("other", "a.ogg"), parts("music")));
	}

	@Test
	void aFoldersOwnFilesComeBeforeItsSubfolders() {
		List<List<String>> tracks = new ArrayList<>(List.of(parts("m", "b", "x.ogg"), parts("m", "z.ogg"),
				parts("m", "a", "y.ogg")));
		tracks.sort(IndexPaths.IN_FOLDER_ORDER);
		assertEquals(List.of(parts("m", "z.ogg"), parts("m", "a", "y.ogg"), parts("m", "b", "x.ogg")), tracks);
	}

	@Test
	void anInvalidIdHasNoPath() {
		assertTrue(IndexPaths.path("a\u0000b").isEmpty());
		assertEquals(Path.of("a"), IndexPaths.path("a").orElseThrow());
	}
}
