package com.ravecraft.mod.core.library;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The folders the player chose to show in the library, and the subfolders of those they excluded (hidden from the
 * library with everything under them). Immutable; paths are absolute and normalized.
 */
public final class LibraryFolders {
	public static final int MAX = 32;
	private static final LibraryFolders EMPTY = new LibraryFolders(List.of(), List.of());

	/** The outcome of adding a folder. */
	public enum Result {
		ADDED, DUPLICATE, INSIDE_EXISTING, REPLACED_CHILDREN, FULL,
		/** An exclusion that is not strictly inside a chosen folder. */
		OUTSIDE_CHOSEN
	}

	/** The outcome of {@link #add} or {@link #exclude} and the lists to keep (unchanged unless added or replaced). */
	public record Added(Result result, LibraryFolders folders) {
	}

	private final List<Path> paths;
	private final List<Path> excluded;

	/**
	 * The given lists, as they are: callers have normalized them and checked the exclusions.
	 *
	 * @param paths the chosen folders
	 * @param excluded the excluded folders
	 */
	LibraryFolders(List<Path> paths, List<Path> excluded) {
		this.paths = List.copyOf(paths);
		this.excluded = List.copyOf(excluded);
	}

	/**
	 * No folder chosen.
	 *
	 * @return the empty folders
	 */
	public static LibraryFolders empty() {
		return EMPTY;
	}

	/**
	 * The given folders made absolute, without duplicates and up to the maximum.
	 *
	 * @param paths the folders chosen
	 * @return the folders
	 */
	public static LibraryFolders of(List<Path> paths) {
		List<Path> list = new ArrayList<>();
		for (Path path : paths) {
			Path normalized = path.toAbsolutePath().normalize();
			if (!list.contains(normalized) && list.size() < MAX) {
				list.add(normalized);
			}
		}
		return new LibraryFolders(list, List.of());
	}

	/**
	 * The chosen folders, absolute and normalized.
	 *
	 * @return the chosen folders
	 */
	public List<Path> paths() {
		return paths;
	}

	/**
	 * The excluded folders, each strictly inside a chosen folder.
	 *
	 * @return the excluded folders
	 */
	public List<Path> excluded() {
		return excluded;
	}

	/**
	 * Adds {@code path}, replacing chosen folders inside it; the result says what happened.
	 *
	 * @param path the folder to add
	 * @return what the addition did
	 */
	public Added add(Path path) {
		List<Path> added = FolderLists.addTo(paths, path.toAbsolutePath().normalize());
		return added == null ? new Added(FolderLists.refusal(paths, path), this)
				: new Added(added.size() <= paths.size() ? Result.REPLACED_CHILDREN : Result.ADDED,
						new LibraryFolders(added, excluded));
	}

	/**
	 * Hides a subfolder of a chosen folder, and everything under it, from the library.
	 *
	 * @param path the folder to hide
	 * @return what the exclusion did
	 */
	public Added exclude(Path path) {
		Path folder = path.toAbsolutePath().normalize();
		if (!FolderLists.insideChosen(paths, folder)) {
			return new Added(Result.OUTSIDE_CHOSEN, this);
		}
		List<Path> added = FolderLists.addTo(excluded, folder);
		return added == null ? new Added(FolderLists.refusal(excluded, folder), this)
				: new Added(added.size() <= excluded.size() ? Result.REPLACED_CHILDREN : Result.ADDED,
						new LibraryFolders(paths, added));
	}

	/**
	 * True when {@code folder} is a chosen folder or lies inside one, so adding it would change nothing.
	 *
	 * @param folder the folder
	 * @return true when the folder is already covered
	 */
	public boolean covers(Path folder) {
		Path at = folder.toAbsolutePath().normalize();
		for (Path chosen : paths) {
			if (at.startsWith(chosen)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Whether {@code folder} itself is excluded.
	 *
	 * @param folder the folder
	 * @return true when the folder is excluded
	 */
	public boolean isExcluded(Path folder) {
		return excluded.contains(folder.toAbsolutePath().normalize());
	}

	/**
	 * True when an excluded folder lies strictly inside {@code folder}.
	 *
	 * @param folder the folder
	 * @return true when it holds an exclusion
	 */
	public boolean holdsExclusion(Path folder) {
		Path at = folder.toAbsolutePath().normalize();
		for (Path hidden : excluded) {
			if (hidden.startsWith(at) && !hidden.equals(at)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * The folders to expand, top down, so every exclusion inside {@code folder} shows: {@code folder} itself and
	 * each folder between it and an excluded one.
	 *
	 * @param folder the folder
	 * @return the folders to expand, top down
	 */
	public List<Path> foldersToReveal(Path folder) {
		Path at = folder.toAbsolutePath().normalize();
		List<Path> open = new ArrayList<>();
		for (Path hidden : excluded) {
			if (!hidden.startsWith(at) || hidden.equals(at)) {
				continue;
			}
			for (Path step = at; !step.equals(hidden); step = step.resolve(hidden.getName(step.getNameCount()))) {
				if (!open.contains(step)) {
					open.add(step);
				}
			}
		}
		open.sort(Comparator.comparingInt(Path::getNameCount));
		return open;
	}

	/**
	 * Shows an excluded folder again.
	 *
	 * @param path the excluded folder
	 * @return the folders without that exclusion
	 */
	public LibraryFolders include(Path path) {
		Path folder = path.toAbsolutePath().normalize();
		if (!excluded.contains(folder)) {
			return this;
		}
		List<Path> kept = new ArrayList<>(excluded);
		kept.remove(folder);
		return new LibraryFolders(paths, kept);
	}

	/**
	 * Drops a chosen folder and the exclusions inside it.
	 *
	 * @param path the chosen folder
	 * @return the folders without it
	 */
	public LibraryFolders remove(Path path) {
		Path folder = path.toAbsolutePath().normalize();
		if (!paths.contains(folder)) {
			return this;
		}
		List<Path> kept = new ArrayList<>(paths);
		kept.remove(folder);
		List<Path> keptExcluded = new ArrayList<>();
		for (Path hidden : excluded) {
			if (!hidden.startsWith(folder)) {
				keptExcluded.add(hidden);
			}
		}
		return new LibraryFolders(kept, keptExcluded);
	}


	/**
	 * The user's Music folder when it exists, otherwise nothing.
	 *
	 * @param home the user's home folder
	 * @return the folders of a first run
	 */
	public static LibraryFolders firstRun(Path home) {
		Path music = home.resolve("Music");
		return Files.isDirectory(music) ? of(List.of(music)) : EMPTY;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof LibraryFolders folders && paths.equals(folders.paths)
				&& excluded.equals(folders.excluded);
	}

	@Override
	public int hashCode() {
		return 31 * paths.hashCode() + excluded.hashCode();
	}

	@Override
	public String toString() {
		return "LibraryFolders" + paths + " excluded " + excluded;
	}
}
