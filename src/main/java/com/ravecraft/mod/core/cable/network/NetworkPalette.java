package com.ravecraft.mod.core.cable.network;

/**
 * The colours of the network tester's view: each output of the media player has its colour, and what stays lit on the
 * way to the aimed speaker is opaque and wide while the rest fades.
 */
public final class NetworkPalette {
	/** The colour of output 2, the right one. */
	public static final int BLUE = 0xFF5AA9F0;
	/** The colour of output 1, the left one. */
	public static final int ORANGE = 0xFFF0A030;
	/** The colour of what is behind no media player. */
	public static final int TEAL = 0xFF7FC8D0;
	/** The colour of the media player. */
	public static final int IVORY = 0xFFF1EFE8;
	/** The colour of a clip. */
	public static final int COPPER = 0xFFE0895F;
	/** The colour of a loose cable's free end. */
	public static final int RED = 0xFFE24B4A;
	/** The colour of the media player's label and of the HUD's text. */
	public static final int WHITE = 0xFFFFFFFF;
	/** An amplifier: violet, a colour no output uses. */
	public static final int VIOLET = 0xFFB57CE6;
	/** A system processor: yellow, a colour no output and no other device uses. */
	public static final int YELLOW = 0xFFE8D04A;
	/** A line splitter and its copy outputs: a cool white, the colour of their line. */
	public static final int COPY_WHITE = 0xFFDDE4EA;
	private static final int OUTPUT_TWO = 2;
	private static final int LIT_ALPHA = 0xFF;
	private static final int DIM_ALPHA = 0x50;
	private static final int FILL_ALPHA = 0x40;
	private static final int DIM_FILL_ALPHA = 0x10;
	private static final int AIMED_FILL_ALPHA = 0x70;
	private static final int ALPHA_SHIFT = 24;
	private static final int RGB = 0xFFFFFF;
	private static final float LINE_WIDTH = 4f;
	private static final float DIM_LINE_WIDTH = 2f;
	private static final float AIMED_LINE_WIDTH = 5f;

	private NetworkPalette() {
	}

	/**
	 * How a device's box is drawn.
	 *
	 * @param stroke the colour of its edges
	 * @param width the width of its edges
	 * @param fill the colour of its faces
	 */
	public record Box(int stroke, float width, int fill) {
	}

	/**
	 * How a cable's lines are drawn.
	 *
	 * @param alpha their alpha, from 0 to 255
	 * @param width their width
	 */
	public record Stroke(int alpha, float width) {
	}

	/**
	 * The colour of the output a device or cable is on.
	 *
	 * @param place where it is in the chain
	 * @return its colour, opaque
	 */
	public static int outputColour(ChainPlace place) {
		if (place.output() == ChainPlace.NO_OUTPUT) {
			return TEAL;
		}
		return place.output() == OUTPUT_TWO ? BLUE : ORANGE;
	}

	/**
	 * A colour with another alpha.
	 *
	 * @param argb the colour
	 * @param alpha the alpha, from 0 to 255
	 * @return the colour with that alpha
	 */
	public static int withAlpha(int argb, int alpha) {
		return alpha << ALPHA_SHIFT | argb & RGB;
	}

	/**
	 * The stroke and fill of a device's box: strongest when aimed at, faint when faded.
	 *
	 * @param colour the device's colour
	 * @param lit whether it stays lit
	 * @param aimed whether the player aims at it
	 * @return how its box is drawn
	 */
	public static Box box(int colour, boolean lit, boolean aimed) {
		if (aimed) {
			return new Box(colour, AIMED_LINE_WIDTH, withAlpha(colour, AIMED_FILL_ALPHA));
		}
		if (lit) {
			return new Box(colour, LINE_WIDTH, withAlpha(colour, FILL_ALPHA));
		}
		return new Box(withAlpha(colour, DIM_ALPHA), DIM_LINE_WIDTH, withAlpha(colour, DIM_FILL_ALPHA));
	}

	/**
	 * The lines of a cable: opaque and wide when lit, faint and thin when faded.
	 *
	 * @param lit whether it stays lit
	 * @return their alpha and width
	 */
	public static Stroke wire(boolean lit) {
		return lit ? new Stroke(LIT_ALPHA, LINE_WIDTH) : new Stroke(DIM_ALPHA, DIM_LINE_WIDTH);
	}
}
