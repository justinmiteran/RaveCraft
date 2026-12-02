package com.ravecraft.mod.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.function.Function;

/** Reads the values of a settings file, collecting whether every setting was present in it. */
final class JsonReading {
	private boolean complete = true;

	/** Whether every setting read so far was in the file. */
	boolean complete() {
		return complete;
	}

	/** Marks the file as lacking a setting, so it is rewritten whole. */
	void incomplete() {
		complete = false;
	}

	/** Whether {@code parent} holds {@code key}; a missing key makes the file incomplete. */
	boolean has(JsonObject parent, String key) {
		boolean present = parent.has(key);
		complete &= present;
		return present;
	}

	/** The object at {@code key}, or an empty object when it is missing or not an object. */
	JsonObject object(JsonObject parent, String key) {
		return has(parent, key) && parent.get(key).isJsonObject() ? parent.getAsJsonObject(key) : new JsonObject();
	}

	/** The number at {@code key}, or {@code fallback} when it is missing. */
	double number(JsonObject parent, String key, double fallback) {
		return has(parent, key) ? parent.get(key).getAsDouble() : fallback;
	}

	/** The boolean at {@code key}, or {@code fallback} when it is missing. */
	boolean bool(JsonObject parent, String key, boolean fallback) {
		return has(parent, key) ? parent.get(key).getAsBoolean() : fallback;
	}

	/** {@code value} as an object, or an empty object when it is not one. */
	static JsonObject asObject(JsonElement value) {
		return value.isJsonObject() ? value.getAsJsonObject() : new JsonObject();
	}

	/** The entry of {@code list} called {@code name}, or {@code fallback}. */
	static <T> T named(List<T> list, String name, Function<T, String> nameOf, T fallback) {
		for (T t : list) {
			if (nameOf.apply(t).equals(name)) {
				return t;
			}
		}
		return fallback;
	}

	/**
	 * Appends to {@code read} the entries of {@code defaults} it lacks, by name; any appended makes the file
	 * incomplete.
	 */
	<T> void addMissing(List<T> read, List<T> defaults, Function<T, String> nameOf) {
		for (T t : defaults) {
			if (read.stream().noneMatch(x -> nameOf.apply(x).equals(nameOf.apply(t)))) {
				complete = false;
				read.add(t);
			}
		}
	}
}
