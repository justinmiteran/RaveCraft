package com.ravecraft.mod.world;

import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

/** Finds the implementations other parts of the mod declare for the game, without the game depending on them. */
public final class Entrypoints {
	/** The entrypoint of the class that sends the game's notices to players. */
	public static final String NOTICES = "ravecraft:notices";

	private Entrypoints() {
	}

	/**
	 * The one implementation of {@code type} declared under {@code key}.
	 *
	 * @param key the entrypoint key in {@code fabric.mod.json}
	 * @param type what it implements
	 * @param <T> that type
	 * @return the implementation
	 * @throws IllegalStateException when none or several are declared
	 */
	public static <T> T single(String key, Class<T> type) {
		List<T> found = FabricLoader.getInstance().getEntrypoints(key, type);
		if (found.size() != 1) {
			throw new IllegalStateException(found.size() + " implementations of " + type.getSimpleName() + " under " + key);
		}
		return found.get(0);
	}
}
