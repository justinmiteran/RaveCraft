package com.ravecraft.mod.core;

/**
 * The pixel as a unit of length: a block is 16 pixels wide, like its texture. Models, sockets, clips and cables are
 * measured in pixels and placed in the world in blocks.
 */
public final class Pixels {
	/** How many pixels make one block. */
	public static final int PER_BLOCK = 16;
	/** One pixel, in blocks. */
	public static final double ONE = 1.0 / PER_BLOCK;

	private Pixels() {
	}

	/**
	 * A length in pixels, in blocks.
	 *
	 * @param pixels the length in pixels, fractions allowed
	 * @return the same length in blocks
	 */
	public static double of(double pixels) {
		return pixels / PER_BLOCK;
	}
}
