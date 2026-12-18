package com.ravecraft.mod.core;

/** Picks the interface scale of a screen too tall for the player's own. */
public final class ScreenScale {
	private ScreenScale() {
	}

	/**
	 * The player's scale, or the largest one under it that leaves the screen enough room.
	 *
	 * @param scale the player's interface scale
	 * @param windowPixels the game window's height, in real pixels
	 * @param needed the height the screen needs, in interface pixels
	 * @return the scale to use, at least 1
	 */
	public static int fit(int scale, int windowPixels, int needed) {
		int fit = scale;
		while (fit > 1 && Math.ceilDiv(windowPixels, fit) < needed) {
			fit--;
		}
		return fit;
	}
}
