package com.ravecraft.mod.core.library;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** The rules of the lists of {@link LibraryFolders}: no folder inside another, at most {@link LibraryFolders#MAX}. */
final class FolderLists {
	private FolderLists() {
	}

	/**
	 * {@code list} with {@code folder} added in place of the entries inside it, or null when it is already there,
	 * inside an entry, or the list is full.
	 */
	static @Nullable List<Path> addTo(List<Path> list, Path folder) {
		for (Path existing : list) {
			if (folder.startsWith(existing)) {
				return null;
			}
		}
		List<Path> kept = new ArrayList<>();
		for (Path existing : list) {
			if (!existing.startsWith(folder)) {
				kept.add(existing);
			}
		}
		if (kept.size() == list.size() && list.size() >= LibraryFolders.MAX) {
			return null;
		}
		kept.add(folder);
		return kept;
	}

	/** Why {@link #addTo} refused {@code path}. */
	static LibraryFolders.Result refusal(List<Path> list, Path path) {
		Path folder = path.toAbsolutePath().normalize();
		if (list.contains(folder)) {
			return LibraryFolders.Result.DUPLICATE;
		}
		for (Path existing : list) {
			if (folder.startsWith(existing)) {
				return LibraryFolders.Result.INSIDE_EXISTING;
			}
		}
		return LibraryFolders.Result.FULL;
	}

	/** Whether {@code folder} lies strictly inside one of {@code chosen}. */
	static boolean insideChosen(List<Path> chosen, Path folder) {
		for (Path root : chosen) {
			if (folder.startsWith(root) && !folder.equals(root)) {
				return true;
			}
		}
		return false;
	}
}
