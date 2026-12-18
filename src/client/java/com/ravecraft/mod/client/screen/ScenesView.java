package com.ravecraft.mod.client.screen;

import org.jspecify.annotations.Nullable;

/** What the scenes page keeps while the screen rebuilds it: the memory chosen, and what the player began to do with it. */
final class ScenesView {
	private int memory;
	private boolean replacing;
	private @Nullable String typed;

	/** The memory chosen, from 0. */
	int memory() {
		return memory;
	}

	/** Chooses a memory. */
	void choose(int next) {
		memory = next;
		cancel();
	}

	/** Forgets what the player began. */
	void cancel() {
		replacing = false;
		typed = null;
	}

	/** Whether the next press on the save button replaces the scene. */
	boolean replacing() {
		return replacing;
	}

	/** Asks for a second press before a scene is replaced. */
	void askToReplace() {
		replacing = true;
	}

	/** The name being typed, null while the player renames nothing. */
	@Nullable String typed() {
		return typed;
	}

	/** Keeps the name being typed. */
	void type(String text) {
		typed = text;
	}
}
