package com.ravecraft.mod.client.screen;

/** How the player last left the screens, kept while the game runs. Client thread only. */
public final class ScreenPreferences {
	private boolean flatView;

	/**
	 * Whether the library shows every track in one list rather than as a tree.
	 *
	 * @return true for the flat list
	 */
	public boolean flatView() {
		return flatView;
	}

	/**
	 * Remembers how the library was last shown.
	 *
	 * @param flat true for the flat list
	 */
	public void flatView(boolean flat) {
		flatView = flat;
	}
}
