package com.ravecraft.mod.core.library;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Every track and playlist found under the chosen folders, with how many tracks each folder holds, subfolders
 * included. It is filled batch by batch while a {@link FlatScan} walks the disk, then {@link #finish finished}; it
 * can be saved and read back so the library shows at once the next time, while a new walk brings it up to date.
 *
 * <p>Not thread-safe: one thread (the client thread) adds to it and reads it.
 */
public final class LibraryIndex {
	/** The chosen folders and the excluded ones an index was built for. */
	public record Scope(List<Path> roots, List<Path> excluded) {
		/**
		 * Copies the lists, so the scope never changes.
		 *
		 * @param excluded the excluded folders
		 * @param roots the chosen folders
		 */
		public Scope {
			roots = List.copyOf(roots);
			excluded = List.copyOf(excluded);
		}

		/** True when {@code path} is under a chosen folder and under no excluded one. */
		boolean covers(Path path) {
			return roots.stream().anyMatch(path::startsWith) && excluded.stream().noneMatch(path::startsWith);
		}
	}

	/** The most entries kept; a walk stops there and the index is then {@link #truncated()}. */
	public static final int LIMIT = 50_000;

	private static final Comparator<SourceNode> BY_NAME =
			Comparator.comparing(SourceNode::name, String.CASE_INSENSITIVE_ORDER).thenComparing(SourceNode::id);

	private final Scope scope;
	private final List<SourceNode> entries = new ArrayList<>();
	private final Map<String, Integer> counts = new HashMap<>();
	private boolean sorted = true;
	private List<SourceNode> view = List.of();
	private boolean complete;
	private boolean truncated;
	private int version;

	/**
	 * An empty index for {@code scope}.
	 *
	 * @param scope the folders to index
	 */
	public LibraryIndex(Scope scope) {
		this.scope = scope;
	}

	/**
	 * An empty index for these chosen and excluded folders.
	 *
	 * @param roots the chosen folders
	 * @param excluded the excluded folders
	 */
	public LibraryIndex(List<Path> roots, List<Path> excluded) {
		this(new Scope(roots, excluded));
	}

	/**
	 * The folders the index was built for.
	 *
	 * @return the scope
	 */
	public Scope scope() {
		return scope;
	}

	/**
	 * Adds a batch found by the walk.
	 *
	 * @param batch the entries found
	 */
	public void add(List<SourceNode> batch) {
		for (SourceNode node : batch) {
			entries.add(node);
			if (node.kind() == SourceNode.Kind.TRACK) {
				count(node.id());
			}
		}
		sorted = false;
		version++;
	}

	/**
	 * Marks the walk over; {@code truncated} when it stopped at {@link #LIMIT}.
	 *
	 * @param truncated true when the walk stopped at the limit
	 */
	public void finish(boolean truncated) {
		complete = true;
		this.truncated = truncated;
		version++;
	}

	/**
	 * True once a walk of the whole scope ended; until then the counts are partial.
	 *
	 * @return true once the walk is complete
	 */
	public boolean complete() {
		return complete;
	}

	/**
	 * Whether the walk stopped at {@link #LIMIT} entries.
	 *
	 * @return true when the walk was truncated
	 */
	public boolean truncated() {
		return truncated;
	}

	/**
	 * Changes on every change, so a view knows when to rebuild.
	 *
	 * @return the version
	 */
	public int version() {
		return version;
	}

	/**
	 * The entries indexed so far.
	 *
	 * @return the number of entries
	 */
	public int size() {
		return entries.size();
	}

	/**
	 * The tracks and playlists sorted by name; the same list is returned until something is added.
	 *
	 * @return the entries sorted by name
	 */
	public List<SourceNode> entries() {
		if (!sorted) {
			entries.sort(BY_NAME);
			view = List.copyOf(entries);
			sorted = true;
		} else if (view.size() != entries.size()) {
			view = List.copyOf(entries);
		}
		return view;
	}

	/**
	 * The tracks under the folder {@code id} (its path), subfolders included.
	 *
	 * @param id the folder's path
	 * @return the number of tracks
	 */
	public int countUnder(String id) {
		return counts.getOrDefault(IndexPaths.key(id), 0);
	}

	/**
	 * Up to {@code max} tracks under the folder {@code id}, subfolders included: a folder's own tracks by name, then
	 * each subfolder's in name order, depth first.
	 *
	 * @param id the folder's path
	 * @param max the most tracks to return
	 * @return the tracks
	 */
	public List<Path> tracksUnder(String id, int max) {
		Optional<Path> folder = IndexPaths.path(id);
		if (folder.isEmpty() || max <= 0) {
			return List.of();
		}
		List<String> base = IndexPaths.parts(folder.get());
		/** A track found under the folder, with its path parts below it. */
		record Found(Path path, List<String> parts) {
		}
		List<Found> found = new ArrayList<>();
		for (SourceNode node : entries) {
			if (node.kind() == SourceNode.Kind.TRACK) {
				IndexPaths.path(node.id()).ifPresent(p -> {
					List<String> parts = IndexPaths.parts(p);
					if (IndexPaths.isUnder(parts, base)) {
						found.add(new Found(p, parts));
					}
				});
			}
		}
		found.sort((a, b) -> IndexPaths.IN_FOLDER_ORDER.compare(a.parts(), b.parts()));
		return found.stream().limit(max).map(Found::path).toList();
	}

	/**
	 * A copy holding only what {@code newScope} still covers. It stays complete only for the same scope: a folder
	 * added since was never walked.
	 *
	 * @param newScope the folders still indexed
	 * @return the restricted copy
	 */
	public LibraryIndex restrictTo(Scope newScope) {
		LibraryIndex copy = new LibraryIndex(newScope);
		List<SourceNode> kept = new ArrayList<>();
		for (SourceNode node : entries) {
			Optional<Path> path = IndexPaths.path(node.id());
			if (path.isPresent() && newScope.covers(path.get())) {
				kept.add(node);
			}
		}
		copy.add(kept);
		if (complete && newScope.equals(scope)) {
			copy.finish(truncated);
		}
		return copy;
	}

	private void count(String id) {
		Optional<Path> path = IndexPaths.path(id);
		if (path.isEmpty()) {
			return;
		}
		for (Path folder = path.get().getParent(); folder != null; folder = folder.getParent()) {
			counts.merge(IndexPaths.key(folder.toString()), 1, Integer::sum);
		}
	}
}
