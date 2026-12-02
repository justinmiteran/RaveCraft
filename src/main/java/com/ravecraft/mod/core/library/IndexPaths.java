package com.ravecraft.mod.core.library;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * How {@link LibraryIndex} compares paths: Windows paths ignore case and the tree and the walk may spell a folder
 * differently, so paths are compared by their lowercase parts.
 */
final class IndexPaths {
	/** A folder's own files by name, then each subfolder's in name order, depth first. */
	static final Comparator<List<String>> IN_FOLDER_ORDER = (pa, pb) -> {
		int shared = Math.min(pa.size(), pb.size()) - 1;
		for (int i = 0; i < shared; i++) {
			int c = pa.get(i).compareTo(pb.get(i));
			if (c != 0) {
				return c;
			}
		}
		if (pa.size() != pb.size()) {
			// A file sits beside folders: the folder's own files come before its subfolders.
			return Integer.compare(pa.size(), pb.size());
		}
		return pa.get(shared).compareTo(pb.get(shared));
	};

	private IndexPaths() {
	}

	/**
	 * The lowercase name of each part of {@code path}, root first.
	 *
	 * @param path the path
	 * @return its parts
	 */
	static List<String> parts(Path path) {
		List<String> parts = new ArrayList<>();
		if (path.getRoot() != null) {
			parts.add(key(path.getRoot().toString()));
		}
		for (Path part : path) {
			parts.add(key(part.toString()));
		}
		return parts;
	}

	/**
	 * Whether a track lies under a folder, both given by their {@link #parts}.
	 *
	 * @param track the track's parts
	 * @param folder the folder's parts
	 * @return true when it is under it, at any depth
	 */
	static boolean isUnder(List<String> track, List<String> folder) {
		return track.size() > folder.size() && track.subList(0, folder.size()).equals(folder);
	}

	/**
	 * The key a path is compared by.
	 *
	 * @param id the path
	 * @return it in lowercase
	 */
	static String key(String id) {
		return id.toLowerCase(Locale.ROOT);
	}

	/**
	 * The path an entry id holds.
	 *
	 * @param id the id
	 * @return its path, or nothing when it is not a valid path
	 */
	static Optional<Path> path(String id) {
		try {
			return Optional.of(Path.of(id));
		} catch (InvalidPathException e) {
			return Optional.empty();
		}
	}
}
