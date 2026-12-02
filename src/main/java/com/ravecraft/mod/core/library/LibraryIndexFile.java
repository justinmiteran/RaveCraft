package com.ravecraft.mod.core.library;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A {@link LibraryIndex} saved as text: a header, the state of the walk, the scope (chosen and excluded folders),
 * then one line per entry, each starting with a one-letter kind and a space.
 */
public final class LibraryIndexFile {
	/** Each entry line starts with a one-letter kind and a space. */
	private static final int ENTRY_PREFIX = 2;
	private static final String HEADER = "ravecraft-library-index 1";

	private LibraryIndexFile() {
	}

	/**
	 * Saves an index as text.
	 *
	 * @param index the index
	 * @param out where the text goes
	 * @throws IOException when the text cannot be written
	 */
	public static void write(LibraryIndex index, Writer out) throws IOException {
		out.write(HEADER + "\n");
		out.write((index.complete() ? "complete" : "partial") + " " + index.truncated() + "\n");
		for (Path root : index.scope().roots()) {
			line(out, "R", root.toString());
		}
		for (Path folder : index.scope().excluded()) {
			line(out, "X", folder.toString());
		}
		for (SourceNode node : index.entries()) {
			line(out, node.kind() == SourceNode.Kind.PLAYLIST ? "P" : "T", node.id());
		}
	}

	/**
	 * Reads an index written by {@link #write}; empty when the text is not one.
	 *
	 * @param in the saved text
	 * @return the index, or empty
	 * @throws IOException when the text cannot be read
	 */
	public static Optional<LibraryIndex> read(Reader in) throws IOException {
		BufferedReader reader = new BufferedReader(in);
		if (!HEADER.equals(reader.readLine())) {
			return Optional.empty();
		}
		String[] state = String.valueOf(reader.readLine()).split(" ");
		if (state.length != 2) {
			return Optional.empty();
		}
		List<Path> roots = new ArrayList<>();
		List<Path> excluded = new ArrayList<>();
		List<SourceNode> nodes = new ArrayList<>();
		for (String line = reader.readLine(); line != null; line = reader.readLine()) {
			Optional<Path> path = line.length() <= ENTRY_PREFIX || line.charAt(ENTRY_PREFIX - 1) != ' '
					? Optional.empty() : IndexPaths.path(line.substring(ENTRY_PREFIX));
			if (path.isPresent()) {
				readEntry(line.charAt(0), path.get(), roots, excluded, nodes);
			}
		}
		LibraryIndex index = new LibraryIndex(roots, excluded);
		index.add(nodes);
		if (state[0].equals("complete")) {
			index.finish(Boolean.parseBoolean(state[1]));
		}
		return Optional.of(index);
	}

	/** Files the entry {@code p} of kind {@code kind} into its list; an unknown kind is skipped. */
	private static void readEntry(char kind, Path p, List<Path> roots, List<Path> excluded, List<SourceNode> nodes) {
		switch (kind) {
			case 'R' -> roots.add(p);
			case 'X' -> excluded.add(p);
			case 'T' -> nodes.add(new SourceNode(p.toString(), SourceNode.Kind.TRACK, AudioFiles.baseName(p), false));
			case 'P' -> {
				Path name = p.getFileName();
				if (name != null) {
					nodes.add(new SourceNode(p.toString(), SourceNode.Kind.PLAYLIST, name.toString(), false));
				}
			}
			default -> {
			}
		}
	}

	private static void line(Writer out, String kind, String path) throws IOException {
		if (path.indexOf('\n') < 0 && path.indexOf('\r') < 0) {
			out.write(kind + " " + path + "\n");
		}
	}
}
