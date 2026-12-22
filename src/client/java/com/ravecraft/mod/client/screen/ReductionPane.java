package com.ravecraft.mod.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** How far a compressor or a limiter turns the sound down now: a value, and a bar in decibels. */
final class ReductionPane {
	/** Where it sits in the digital mixer's screen, beside the curve. */
	static final int X = 239;
	/** Its top there. */
	static final int Y = 24;
	/** A segment of the bar stands for 1 dB. */
	private static final int SEGMENTS = 24;
	private static final int PITCH = 7;
	private static final int SEGMENT_W = 5;
	private static final int BAR_Y = 14;
	private static final int BAR_H = 10;
	private static final int MARKS_Y = 28;
	private static final int MARK_EVERY = 6;
	private static final int UNLIT = 0xFF3A261A;
	private static final int LABEL = 0xFFD0D0D0;
	private static final int MARK = 0xFF82828C;

	private ReductionPane() {
	}

	/**
	 * Draws it.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param x its left edge
	 * @param y its top
	 * @param reduction the reduction now, in decibels
	 * @param on whether the treatment works: without it, no value shows
	 */
	static void draw(GuiGraphicsExtractor graphics, Font font, int x, int y, int reduction, boolean on) {
		graphics.text(font, MixerText.text("label.reduction"), x, y, LABEL, false);
		if (on) {
			String value = MixerText.decibels(-reduction).getString();
			int right = x + (SEGMENTS - 1) * PITCH + SEGMENT_W;
			graphics.text(font, value, right - font.width(value), y, VoieStrip.COPPER, false);
		}
		for (int i = 0; i < SEGMENTS; i++) {
			int left = x + i * PITCH;
			graphics.fill(left, y + BAR_Y, left + SEGMENT_W, y + BAR_Y + BAR_H, i < reduction ? VoieStrip.COPPER : UNLIT);
		}
		for (int db = 0; db <= SEGMENTS; db += MARK_EVERY) {
			String mark = Integer.toString(db);
			graphics.text(font, mark, x + db * PITCH - font.width(mark) / 2, y + MARKS_Y, MARK, false);
		}
	}
}
