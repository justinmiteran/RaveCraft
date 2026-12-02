package com.ravecraft.mod.core.library;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** {@link LibraryFolders} saved as JSON: {@code {"folders": [...], "excluded": [...]}}, absolute paths as strings. */
public final class LibraryFoldersJson {
	private static final Gson GSON = new Gson();
	private static final int MAX = LibraryFolders.MAX;

	private LibraryFoldersJson() {
	}

	/**
	 * Malformed or unexpected JSON gives empty lists; bad entries are skipped, each list is capped at MAX, and
	 * exclusions outside the chosen folders are dropped.
	 *
	 * @param json the saved text
	 * @return the folders read
	 */
	public static LibraryFolders read(String json) {
		try {
			JsonElement root = JsonParser.parseString(json);
			if (!root.isJsonObject()) {
				return LibraryFolders.empty();
			}
			List<Path> folders = pathsOf(root.getAsJsonObject().get("folders"));
			List<Path> excluded = new ArrayList<>();
			for (Path hidden : pathsOf(root.getAsJsonObject().get("excluded"))) {
				if (FolderLists.insideChosen(folders, hidden)) {
					excluded.add(hidden);
				}
			}
			return new LibraryFolders(folders, excluded);
		} catch (RuntimeException e) {
			return LibraryFolders.empty();
		}
	}

	/** The valid absolute paths of a JSON array, normalized, without duplicates, at most MAX. */
	private static List<Path> pathsOf(@Nullable JsonElement array) {
		List<Path> list = new ArrayList<>();
		if (array == null || !array.isJsonArray()) {
			return list;
		}
		for (JsonElement element : array.getAsJsonArray()) {
			if (list.size() >= MAX) {
				break;
			}
			Path path = absolute(element);
			if (path != null && !list.contains(path)) {
				list.add(path);
			}
		}
		return list;
	}

	/** The normalized absolute path a JSON string holds; null for anything else, a blank or an invalid path. */
	private static @Nullable Path absolute(JsonElement element) {
		if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
			return null;
		}
		String text = element.getAsString();
		if (text.isBlank()) {
			return null;
		}
		try {
			Path raw = Path.of(text);
			return raw.isAbsolute() ? raw.normalize() : null;
		} catch (RuntimeException e) {
			return null;
		}
	}

	/**
	 * The chosen and excluded folders as the JSON {@link #read} reads.
	 *
	 * @param folders the folders
	 * @return the JSON text
	 */
	public static String write(LibraryFolders folders) {
		JsonObject root = new JsonObject();
		root.add("folders", array(folders.paths()));
		root.add("excluded", array(folders.excluded()));
		return GSON.toJson(root);
	}

	private static JsonArray array(List<Path> paths) {
		JsonArray array = new JsonArray();
		for (Path path : paths) {
			array.add(path.toString());
		}
		return array;
	}
}
