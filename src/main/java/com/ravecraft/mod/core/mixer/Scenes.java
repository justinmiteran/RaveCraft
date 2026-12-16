package com.ravecraft.mod.core.mixer;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * The memories of a digital table, kept by its Master block.
 *
 * @param all the memories, always {@link #COUNT}, the empty ones as {@link Scene#EMPTY}
 */
public record Scenes(List<Scene> all) {
	/** How many a table has. */
	public static final int COUNT = 8;
	/** No scene saved. */
	public static final Scenes EMPTY = new Scenes(List.of());

	/** Pads or cuts the memories. */
	public Scenes {
		all = Stream.concat(all.stream(), Stream.generate(() -> Scene.EMPTY)).limit(COUNT).toList();
	}

	/**
	 * What a window shows of a memory.
	 *
	 * @param filled whether it holds a scene
	 * @param name its name
	 */
	public record Label(boolean filled, String name) {
	}

	/**
	 * Whether every memory is empty.
	 *
	 * @return true when there is nothing to keep
	 */
	public boolean none() {
		return equals(EMPTY);
	}

	/**
	 * One memory.
	 *
	 * @param memory which, from 0
	 * @return its scene; {@link Scene#EMPTY} when out of range
	 */
	public Scene get(int memory) {
		return memory < 0 || memory >= COUNT ? Scene.EMPTY : all.get(memory);
	}

	/**
	 * These memories with one replaced.
	 *
	 * @param memory which, from 0; ignored when out of range
	 * @param scene what it holds
	 * @return the new memories
	 */
	public Scenes with(int memory, Scene scene) {
		if (memory < 0 || memory >= COUNT) {
			return this;
		}
		List<Scene> next = new ArrayList<>(all);
		next.set(memory, scene);
		return new Scenes(next);
	}

	/**
	 * These memories after blocks joined on the right of the table, or left from there.
	 *
	 * @param by how many more blocks there are; negative when they left
	 * @return the new memories
	 */
	public Scenes pushed(int by) {
		return new Scenes(all.stream().map(scene -> scene.pushed(by)).toList());
	}

	/**
	 * What a window shows of them.
	 *
	 * @return one label per memory
	 */
	public List<Label> labels() {
		return all.stream().map(scene -> new Label(scene.filled(), scene.name())).toList();
	}
}
