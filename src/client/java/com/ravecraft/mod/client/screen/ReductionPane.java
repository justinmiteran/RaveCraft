package com.ravecraft.mod.client.screen;

import java.util.function.DoubleUnaryOperator;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The curve of a compressor or a limiter, and beside it a bar of how far it turns the sound down now. */
final class ReductionPane {
	private static final int CURVE = 76;
	private static final int BAR_X = 80;
	private static final int BAR_W = 4;
	/** A segment of the bar stands for 1 dB. */
	private static final int SEGMENTS = 25;
	private static final int SEGMENT = 3;
	private static final int UNLIT = 0xFF3A261A;

	private ReductionPane() {
	}

	/**
	 * Draws them.
	 *
	 * @param graphics where to draw
	 * @param x the curve's left edge
	 * @param y its top
	 * @param outDb the level out for each level in, in decibels
	 * @param reduction the reduction now, in decibels
	 */
	static void draw(GuiGraphicsExtractor graphics, int x, int y, DoubleUnaryOperator outDb, int reduction) {
		CurvePane.levels(graphics, x, y, CURVE, outDb);
		for (int i = 0; i < SEGMENTS; i++) {
			int top = y + i * SEGMENT;
			graphics.fill(x + BAR_X, top, x + BAR_X + BAR_W, top + 2, i < reduction ? VoieStrip.COPPER : UNLIT);
		}
	}
}
