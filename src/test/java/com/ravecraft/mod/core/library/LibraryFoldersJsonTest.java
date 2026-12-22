package com.ravecraft.mod.core.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LibraryFoldersJsonTest {
	@TempDir
	Path dir;

	private static String quoted(Path path) {
		return "\"" + path.toString().replace("\\", "\\\\") + "\"";
	}

	@Test
	void malformedJsonIsReportedNotReadAsNoFolder() {
		assertTrue(LibraryFoldersJson.read("{not json").isEmpty());
		assertTrue(LibraryFoldersJson.read("[1,2]").isEmpty());
		assertTrue(LibraryFoldersJson.read("").isEmpty());
	}

	@Test
	void unknownFieldsAndBadEntriesAreSkipped() {
		String json = "{\"other\":1,\"folders\":[3,null," + quoted(dir.resolve("a")) + "]}";
		assertEquals(List.of(dir.resolve("a")), LibraryFoldersJson.read(json).orElseThrow().paths());
	}

	@Test
	void tooManyFoldersKeepsFirstThirtyTwo() {
		List<String> names = new ArrayList<>();
		for (int i = 0; i < 40; i++) {
			names.add(quoted(dir.resolve("f" + i)));
		}
		LibraryFolders folders = LibraryFoldersJson.read("{\"folders\":[" + String.join(",", names) + "]}").orElseThrow();
		assertEquals(LibraryFolders.MAX, folders.paths().size());
		assertEquals(dir.resolve("f0"), folders.paths().get(0));
	}

	@Test
	void jsonRoundTrips() {
		LibraryFolders folders = LibraryFolders.empty()
				.add(dir.resolve("a")).folders()
				.add(dir.resolve("b")).folders();
		assertEquals(folders, LibraryFoldersJson.read(LibraryFoldersJson.write(folders)).orElseThrow());
	}

	@Test
	void fromJsonSkipsBlankAndRelative() {
		String json = "{\"folders\":[\"\",\"   \",\"music\",\"../up\"," + quoted(dir.resolve("a")) + "]}";
		assertEquals(List.of(dir.resolve("a")), LibraryFoldersJson.read(json).orElseThrow().paths());
	}

	@Test
	void exclusionsSurviveJson() {
		LibraryFolders folders = LibraryFolders.empty().add(dir).folders().exclude(dir.resolve("a")).folders();
		assertEquals(folders, LibraryFoldersJson.read(LibraryFoldersJson.write(folders)).orElseThrow());
		assertEquals(List.of(), LibraryFoldersJson.read("{\"folders\":[" + quoted(dir) + "]}").orElseThrow().excluded());
	}
}
