package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.core.mixer.BandPick;
import com.ravecraft.mod.core.mixer.EqBand;
import com.ravecraft.mod.core.mixer.EqCurve;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Function;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * An equalizer's curve in the digital mixer's screen, with the number of each band on it.
 *
 * @param <T> the settings the equalizer is in
 */
final class BandCurve<T> {
	private static final int NUMBER_W = 7;
	private static final int NUMBER_H = 9;
	/** How far the centre of a number stays from the glass's edges, its frame included. */
	private static final int EDGE_X = NUMBER_W / 2 + 2;
	private static final int EDGE_Y = NUMBER_H / 2 + 2;
	private static final int WHITE = 0xFFFFFFFF;

	private final Function<T, List<EqBand>> bands;
	private final FrequencyCurve<T> curve;

	/** The curve of the settings, whose bands are {@code bands}. */
	BandCurve(Function<T, List<EqBand>> bands, Function<T, EqCurve> compute) {
		this.bands = bands;
		this.curve = new FrequencyCurve<>(DigitalLayout.GLASS_W, DigitalLayout.GLASS_H, -VoieSettings.MAX_EQ,
				VoieSettings.MAX_EQ, compute);
	}

	/** The band whose number is under a press, from the screen's corner. */
	OptionalInt at(T now, double x, double y) {
		return BandPick.nearest(points(now), x, y);
	}

	/** Where each number is on the curve last drawn, from the screen's corner. */
	private List<BandPick.Point> points(T now) {
		return bands.apply(now).stream().map(band -> new BandPick.Point(
				DigitalLayout.GLASS_X + Math.clamp(curve.column(band.hz()), EDGE_X, DigitalLayout.GLASS_W - 1 - EDGE_X),
				DigitalLayout.GLASS_Y + Math.clamp(curve.row(band.hz()), EDGE_Y, DigitalLayout.GLASS_H - 1 - EDGE_Y)))
				.toList();
	}

	/**
	 * Draws the curve, then the numbers.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param now the settings
	 * @param chosen the band framed, from 0
	 * @param x the screen's left edge
	 * @param y the screen's top
	 */
	void draw(GuiGraphicsExtractor graphics, Font font, T now, int chosen, int x, int y) {
		curve.draw(graphics, now, x + DigitalLayout.GLASS_X, y + DigitalLayout.GLASS_Y);
		List<BandPick.Point> points = points(now);
		for (int band = 0; band < points.size(); band++) {
			if (band != chosen) {
				number(graphics, font, band, x + points.get(band).x(), y + points.get(band).y());
			}
		}
		// the chosen one last, over any other on the same spot
		int left = x + points.get(chosen).x();
		int top = y + points.get(chosen).y();
		graphics.fill(left - NUMBER_W / 2 - 1, top - NUMBER_H / 2 - 1, left + NUMBER_W / 2 + 2, top + NUMBER_H / 2 + 2, WHITE);
		number(graphics, font, chosen, left, top);
	}

	/** Draws a band's number centred on a point. */
	private static void number(GuiGraphicsExtractor graphics, Font font, int band, int x, int y) {
		int left = x - NUMBER_W / 2;
		int top = y - NUMBER_H / 2;
		graphics.fill(left, top, left + NUMBER_W, top + NUMBER_H, VoieStrip.BLUE);
		graphics.text(font, Integer.toString(band + 1), left + 1, top + 1, WHITE, false);
	}
}
