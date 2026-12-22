package com.ravecraft.mod.datagen.model;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.ravecraft.mod.RaveCraft;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.client.data.models.model.ModelInstance;
import net.minecraft.resources.Identifier;

/**
 * Where the mod's block and item textures live. {@code tools/textures} writes them in family folders
 * ({@code textures/block/amplifier/touring_amplifier_front.png}, table in {@code tools/textures/folders.py}), while
 * the model helpers, vanilla's included, name them flat ({@code ravecraft:block/touring_amplifier_front}): models
 * written through {@link #relocating} get the folder added, read from the textures on disk.
 */
final class Textures {
	private static final String ROOT = "assets/" + RaveCraft.MOD_ID + "/textures";
	private static final String PREFIX = RaveCraft.MOD_ID + ":";
	private static final String[] KINDS = {"block", "item"};
	private static final String PNG = ".png";

	/** Flat path ({@code block/<name>}) to real path ({@code block/<folder>/<name>}). */
	private final Map<String, String> paths;

	private Textures(Map<String, String> paths) {
		this.paths = Map.copyOf(paths);
	}

	/**
	 * The textures of the mod that {@code output} generates for.
	 *
	 * @param output the pack output, which knows the mod's resources
	 * @return the textures found
	 */
	static Textures of(FabricPackOutput output) {
		Path root = output.getModContainer().findPath(ROOT)
				.orElseThrow(() -> new IllegalStateException("no " + ROOT + " in the mod's resources"));
		Map<String, String> paths = new HashMap<>();
		for (String kind : KINDS) {
			index(root, kind, paths);
		}
		return new Textures(paths);
	}

	/** Adds every {@code <kind>/**}{@code /<name>.png} under {@code root}, refusing two textures of one name. */
	private static void index(Path root, String kind, Map<String, String> paths) {
		Path dir = root.resolve(kind);
		try (Stream<Path> files = Files.walk(dir)) {
			files.filter(file -> file.getFileName().toString().endsWith(PNG)).forEach(file -> {
				String path = kind + "/" + dir.relativize(file).toString().replace('\\', '/');
				String name = file.getFileName().toString();
				String flat = kind + "/" + name.substring(0, name.length() - PNG.length());
				String other = paths.put(flat, path.substring(0, path.length() - PNG.length()));
				if (other != null) {
					throw new IllegalStateException("two textures named " + flat + ": " + other + ", " + path);
				}
			});
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * A model output that adds the folder to the mod's flat texture names before passing models on.
	 *
	 * @param output where the models go
	 * @return the relocating output
	 */
	BiConsumer<Identifier, ModelInstance> relocating(BiConsumer<Identifier, ModelInstance> output) {
		return (id, model) -> output.accept(id, () -> relocated(model.get()));
	}

	private JsonElement relocated(JsonElement model) {
		JsonElement copy = model.deepCopy();
		if (copy.isJsonObject() && copy.getAsJsonObject().has("textures")) {
			JsonObject textures = copy.getAsJsonObject().getAsJsonObject("textures");
			for (Map.Entry<String, JsonElement> slot : textures.entrySet()) {
				slot.setValue(new JsonPrimitive(relocated(slot.getValue().getAsString())));
			}
		}
		return copy;
	}

	/** {@code ravecraft:block/<name>} as {@code ravecraft:block/<folder>/<name>}; other references unchanged. */
	private String relocated(String texture) {
		if (!texture.startsWith(PREFIX)) {
			return texture;
		}
		String flat = texture.substring(PREFIX.length());
		String path = paths.get(flat);
		if (path == null && flat.indexOf('/') == flat.lastIndexOf('/')) {
			throw new IllegalStateException("no texture " + texture + " under " + ROOT);
		}
		return path == null ? texture : PREFIX + path;
	}
}
