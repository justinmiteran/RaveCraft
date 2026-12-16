package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.core.mixer.EqCurve;
import com.ravecraft.mod.core.mixer.VoieSettings;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A pane that shows what a voie's filters do from 20 Hz to 20 kHz. The curve is computed again only when the settings
 * change, not at each frame.
 */
final class FrequencyCurve {
	private final int w;
	private final int h;
	private final double topDb;
	private final double bottomDb;
	private final double[] heights;
	private VoieSettings shown;
	private EqCurve curve = new EqCurve(VoieSettings.DEFAULT);

	/**
	 * A pane of {@code w} by {@code h} pixels.
	 *
	 * @param w its width
	 * @param h its height
	 * @param bottomDb the gain at its bottom, in decibels
	 * @param topDb the gain at its top
	 */
	FrequencyCurve(int w, int h, double bottomDb, double topDb) {
		this.w = w;
		this.h = h;
		this.bottomDb = bottomDb;
		this.topDb = topDb;
		this.heights = new double[w - 2];
	}

	/** Draws the curve of some settings with the pane's corner at (x, y). */
	void draw(GuiGraphicsExtractor graphics, VoieSettings voie, int x, int y) {
		if (!voie.equals(shown)) {
			shown = voie;
			curve = new EqCurve(voie);
			for (int i = 0; i < heights.length; i++) {
				heights[i] = height(EqCurve.hz(i / (heights.length - 1.0)));
			}
		}
		CurvePane.draw(graphics, x, y, w, h, i -> heights[i]);
	}

	private double height(double hz) {
		return (curve.db(hz) - bottomDb) / (topDb - bottomDb);
	}

	/** The column of a frequency, from the pane's left edge. */
	int column(int hz) {
		return 1 + (int) Math.round(EqCurve.place(hz) * (heights.length - 1));
	}

	/** The row of the last curve drawn at a frequency, from the pane's top. */
	int row(int hz) {
		return CurvePane.row(height(hz), h);
	}
}
