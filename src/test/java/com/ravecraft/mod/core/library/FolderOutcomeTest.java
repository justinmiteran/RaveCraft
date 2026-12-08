package com.ravecraft.mod.core.library;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.library.LibraryFolders.Result;
import org.junit.jupiter.api.Test;

class FolderOutcomeTest {
	@Test
	void addedIsSaved() {
		assertEquals(new FolderOutcome(true, "added", false), FolderOutcome.ofAdd(Result.ADDED));
	}

	@Test
	void replacedIsSaved() {
		assertEquals(new FolderOutcome(true, "replaced", false), FolderOutcome.ofAdd(Result.REPLACED_CHILDREN));
	}

	@Test
	void duplicateWarns() {
		assertEquals(new FolderOutcome(false, "duplicate", true), FolderOutcome.ofAdd(Result.DUPLICATE));
	}

	@Test
	void insideExistingWarns() {
		assertEquals(new FolderOutcome(false, "inside_existing", true), FolderOutcome.ofAdd(Result.INSIDE_EXISTING));
	}

	@Test
	void fullWarns() {
		assertEquals(new FolderOutcome(false, "full", true), FolderOutcome.ofAdd(Result.FULL));
	}

	@Test
	void outsideChosenDoesNothing() {
		assertEquals(new FolderOutcome(false, "", false), FolderOutcome.ofAdd(Result.OUTSIDE_CHOSEN));
	}

	@Test
	void excludedIsSaved() {
		assertEquals(new FolderOutcome(true, "excluded", false), FolderOutcome.ofExclude(Result.ADDED));
	}

	@Test
	void excludedReplacedIsSaved() {
		assertEquals(new FolderOutcome(true, "excluded_replaced", false),
				FolderOutcome.ofExclude(Result.REPLACED_CHILDREN));
	}

	@Test
	void alreadyExcludedWarns() {
		assertEquals(new FolderOutcome(false, "already_excluded", true), FolderOutcome.ofExclude(Result.DUPLICATE));
	}

	@Test
	void insideExcludedWarns() {
		assertEquals(new FolderOutcome(false, "inside_excluded", true),
				FolderOutcome.ofExclude(Result.INSIDE_EXISTING));
	}

	@Test
	void excludeFullWarns() {
		assertEquals(new FolderOutcome(false, "full", true), FolderOutcome.ofExclude(Result.FULL));
	}

	@Test
	void excludeOutsideChosenDoesNothing() {
		assertEquals(new FolderOutcome(false, "", false), FolderOutcome.ofExclude(Result.OUTSIDE_CHOSEN));
	}
}
