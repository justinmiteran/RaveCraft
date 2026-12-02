package com.ravecraft.mod.core.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.library.LibraryFolders.Added;
import com.ravecraft.mod.core.library.LibraryFolders.Result;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LibraryFoldersTest {
	@TempDir
	Path dir;

	@Test
	void addRejectsDuplicate() {
		LibraryFolders one = LibraryFolders.empty().add(dir.resolve("a")).folders();
		Added again = one.add(dir.resolve("a"));
		assertEquals(Result.DUPLICATE, again.result());
		assertEquals(one, again.folders());
	}

	@Test
	void addRejectsFolderInsideExisting() {
		LibraryFolders one = LibraryFolders.empty().add(dir.resolve("a")).folders();
		Added inner = one.add(dir.resolve("a").resolve("b"));
		assertEquals(Result.INSIDE_EXISTING, inner.result());
		assertEquals(one, inner.folders());
	}

	@Test
	void addReplacesChildren() {
		LibraryFolders folders = LibraryFolders.empty()
				.add(dir.resolve("a").resolve("x")).folders()
				.add(dir.resolve("c")).folders()
				.add(dir.resolve("a").resolve("y")).folders();
		Added parent = folders.add(dir.resolve("a"));
		assertEquals(Result.REPLACED_CHILDREN, parent.result());
		assertEquals(List.of(dir.resolve("c"), dir.resolve("a")), parent.folders().paths());
	}

	@Test
	void capsAtThirtyTwo() {
		LibraryFolders folders = LibraryFolders.empty();
		for (int i = 0; i < LibraryFolders.MAX; i++) {
			Added added = folders.add(dir.resolve("f" + i));
			assertEquals(Result.ADDED, added.result());
			folders = added.folders();
		}
		Added extra = folders.add(dir.resolve("extra"));
		assertEquals(Result.FULL, extra.result());
		assertEquals(LibraryFolders.MAX, extra.folders().paths().size());
	}

	@Test
	void removeAbsentKeepsList() {
		LibraryFolders one = LibraryFolders.empty().add(dir.resolve("a")).folders();
		assertEquals(one, one.remove(dir.resolve("zzz")));
		assertTrue(one.remove(dir.resolve("a")).paths().isEmpty());
	}

	@Test
	void firstRunUsesMusicFolder() throws IOException {
		assertTrue(LibraryFolders.firstRun(dir).paths().isEmpty());
		Files.createDirectory(dir.resolve("Music"));
		assertEquals(List.of(dir.resolve("Music")), LibraryFolders.firstRun(dir).paths());
	}

	@Test
	void siblingWithSharedPrefixIsNotInside() {
		LibraryFolders a = LibraryFolders.empty().add(dir.resolve("a")).folders();
		assertEquals(Result.ADDED, a.add(dir.resolve("ab")).result());
		LibraryFolders ab = LibraryFolders.empty().add(dir.resolve("ab")).folders();
		assertEquals(Result.ADDED, ab.add(dir.resolve("a")).result());
	}

	@Test
	void addNormalizesPath() {
		LibraryFolders a = LibraryFolders.empty().add(dir.resolve("a")).folders();
		assertEquals(Result.DUPLICATE, a.add(dir.resolve("x").resolve("..").resolve("a")).result());
	}

	@Test
	void excludeKeepsASubfolderOfAChosenFolder() {
		LibraryFolders music = LibraryFolders.empty().add(dir).folders();
		Added jingles = music.exclude(dir.resolve("Jingles"));
		assertEquals(Result.ADDED, jingles.result());
		assertEquals(List.of(dir.resolve("Jingles")), jingles.folders().excluded());
		assertEquals(List.of(dir), jingles.folders().paths());
	}

	@Test
	void excludeRejectsAFolderOutsideTheChosenOnes() {
		LibraryFolders music = LibraryFolders.empty().add(dir.resolve("Music")).folders();
		assertEquals(Result.OUTSIDE_CHOSEN, music.exclude(dir.resolve("Videos")).result());
		assertEquals(Result.OUTSIDE_CHOSEN, music.exclude(dir.resolve("Music")).result(), "a chosen folder itself");
	}

	@Test
	void excludeRejectsDuplicatesAndFoldersAlreadyExcluded() {
		LibraryFolders one = LibraryFolders.empty().add(dir).folders().exclude(dir.resolve("a")).folders();
		assertEquals(Result.DUPLICATE, one.exclude(dir.resolve("a")).result());
		assertEquals(Result.INSIDE_EXISTING, one.exclude(dir.resolve("a").resolve("b")).result());
	}

	@Test
	void excludeReplacesTheExclusionsItContains() {
		LibraryFolders two = LibraryFolders.empty().add(dir).folders()
				.exclude(dir.resolve("a").resolve("b")).folders()
				.exclude(dir.resolve("a").resolve("c")).folders();
		Added parent = two.exclude(dir.resolve("a"));
		assertEquals(Result.REPLACED_CHILDREN, parent.result());
		assertEquals(List.of(dir.resolve("a")), parent.folders().excluded());
	}

	@Test
	void includeDropsAnExclusion() {
		LibraryFolders one = LibraryFolders.empty().add(dir).folders().exclude(dir.resolve("a")).folders();
		assertEquals(List.of(), one.include(dir.resolve("a")).excluded());
	}

	@Test
	void removingAChosenFolderDropsItsExclusions() {
		LibraryFolders folders = LibraryFolders.empty().add(dir.resolve("m")).folders()
				.add(dir.resolve("n")).folders()
				.exclude(dir.resolve("m").resolve("x")).folders()
				.exclude(dir.resolve("n").resolve("y")).folders();
		assertEquals(List.of(dir.resolve("n").resolve("y")), folders.remove(dir.resolve("m")).excluded());
	}

	@Test
	void knowsWhichFoldersAreExcludedOrHoldAnExclusion() {
		Path deep = dir.resolve("a").resolve("b").resolve("c");
		LibraryFolders folders = LibraryFolders.empty().add(dir).folders().exclude(deep).folders();
		assertTrue(folders.isExcluded(deep));
		assertFalse(folders.isExcluded(dir.resolve("a")));
		assertTrue(folders.holdsExclusion(dir));
		assertTrue(folders.holdsExclusion(dir.resolve("a").resolve("b")));
		assertFalse(folders.holdsExclusion(deep), "an excluded folder does not hold itself");
		assertFalse(folders.holdsExclusion(dir.resolve("z")));
	}

	@Test
	void revealOpensEveryFolderDownToTheExclusionsInside() {
		LibraryFolders folders = LibraryFolders.empty().add(dir).folders()
				.exclude(dir.resolve("a").resolve("b").resolve("c")).folders()
				.exclude(dir.resolve("a").resolve("x")).folders()
				.exclude(dir.resolve("other")).folders();
		assertEquals(List.of(dir.resolve("a"), dir.resolve("a").resolve("b")), folders.foldersToReveal(dir.resolve("a")));
		assertEquals(List.of(dir, dir.resolve("a"), dir.resolve("a").resolve("b")), folders.foldersToReveal(dir));
	}

	@Test
	void aFolderIsCoveredWhenChosenOrInsideAChosenOne() {
		Path music = Path.of("music").toAbsolutePath();
		LibraryFolders folders = LibraryFolders.of(List.of(music));
		assertTrue(folders.covers(music));
		assertTrue(folders.covers(music.resolve("Chill")));
		assertFalse(folders.covers(music.getParent()), "a parent can still be added: it replaces its children");
		assertFalse(folders.covers(Path.of("other").toAbsolutePath()));
	}
}
