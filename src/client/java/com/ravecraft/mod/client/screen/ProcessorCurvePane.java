package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.mixer.EqCurve;
import com.ravecraft.mod.core.processor.ProcessorCurve;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * The pane over the processor's strips: the band of each group of outputs that cut alike, from 20 Hz to 20 kHz, named
 * by its outputs and the preset it matches, with a dashed mark at 100 Hz where tops and subs part.
 */
final class ProcessorCurvePane {
	/** The colours of the groups, in order; a strip's title takes its group's. */
	static final int[] COLORS = {SpeakerSprites.COPPER, SpeakerSprites.TEXT, SpeakerSprites.COPPER_LIGHT, 0xFFA0A0A0};
	private static final double TOP_DB = 6;
	private static final double FLOOR_DB = -36;
	private static final int CROSSOVER_HZ = 100;
	private static final int[] MARKS = {CROSSOVER_HZ, 1000, 10_000};
	private static final int INSET = 3;
	private static final int LINE_H = 8;

	private ProcessorCurvePane() {
	}

	/**
	 * Draws the pane.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param area the pane's left edge, top, width and height
	 * @param settings the processor's settings
	 */
	static void draw(GuiGraphicsExtractor graphics, Font font, int[] area, ProcessorSettings settings) {
		int x = area[0];
		int y = area[1];
		int w = area[2];
		int h = area[3];
		CurvePane.glass(graphics, x, y, w, h);
		for (int hz : MARKS) {
			int column = column(x, w, hz);
			CurvePane.line(graphics, column, y, h, hz == CROSSOVER_HZ);
			Component mark = ProcessorText.hz(hz);
			int markX = Math.min(column + 2, x + w - INSET - font.width(mark));
			graphics.text(font, mark, markX, y + h - LINE_H - 1, CurvePane.MARK, false);
		}
		List<ProcessorCurve.Group> groups = ProcessorCurve.groups(settings);
		for (int i = 0; i < groups.size(); i++) {
			ProcessorCurve.Group group = groups.get(i);
			int color = COLORS[i % COLORS.length];
			CurvePane.curve(graphics, area, column -> height(settings, group, column, w), color);
			Component name = ProcessorText.group(group);
			graphics.text(font, name, x + w - INSET - font.width(name), y + INSET + i * LINE_H, color, false);
		}
	}

	/**
	 * The colour of an output's group on the pane: its strip's title takes it.
	 *
	 * @param settings the processor's settings
	 * @param output the output, from 0
	 * @return the colour, or grey once the output is muted and drawn in no group
	 */
	static int color(ProcessorSettings settings, int output) {
		List<ProcessorCurve.Group> groups = ProcessorCurve.groups(settings);
		for (int i = 0; i < groups.size(); i++) {
			if (groups.get(i).outputs().contains(output)) {
				return COLORS[i % COLORS.length];
			}
		}
		return COLORS[COLORS.length - 1];
	}

	/** The height of a group's band in a column of the pane, the first output of the group standing for all. */
	private static double height(ProcessorSettings settings, ProcessorCurve.Group group, int column, int w) {
		double hz = EqCurve.hz((double) column / (w - 3));
		double db = ProcessorCurve.db(settings.output(group.outputs().getFirst()), hz);
		return (db - FLOOR_DB) / (TOP_DB - FLOOR_DB);
	}

	private static int column(int x, int w, int hz) {
		return x + 1 + (int) Math.round(EqCurve.place(hz) * (w - 3));
	}
}
