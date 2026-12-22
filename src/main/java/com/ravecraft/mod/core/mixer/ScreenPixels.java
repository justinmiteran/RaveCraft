package com.ravecraft.mod.core.mixer;

import java.util.ArrayList;
import java.util.List;

/**
 * What a digital mixer block's screen lights: the real level of its two halves, and each voie's equalizer. The columns
 * and rows are those of the screen in {@code tools/textures/digital_mixer.py}, which paints the meters dark.
 */
public final class ScreenPixels {
	private static final int LEFT_METER = 9;
	private static final int RIGHT_METER = 2;
	private static final int METER_ROW = 3;
	private static final int SEGMENTS = 7;
	private static final int GREEN_SEGMENTS = 4;
	private static final int YELLOW_SEGMENTS = 6;
	private static final int GREEN = 0x50BE50;
	private static final int YELLOW = 0xE6C83C;
	private static final int RED = 0xE23A2C;
	private static final int CURVE = 0x3CC8DC;
	/** From a half's first meter column to its curve's high band; the low one is on the left facing the table. */
	private static final int CURVE_OFFSET = 3;
	private static final int FLAT_ROW = 6;
	private static final double CURVE_ROWS = 3;
	private static final double MIDS_HZ = 200;
	private static final double HIGHS_HZ = 2_000;

	private ScreenPixels() {
	}

	/** What half a screen shows. */
	public sealed interface Half {
	}

	/**
	 * A voie: its level on both columns, and what its equalizer does most to the bass, the mids and the highs.
	 *
	 * @param settings its settings
	 * @param peak its peak amplitude, 1 at full scale
	 */
	public record Voie(VoieSettings settings, float peak) implements Half {
	}

	/**
	 * The Master: a column per side.
	 *
	 * @param left the left peak amplitude
	 * @param right the right one
	 */
	public record Master(float left, float right) implements Half {
	}

	/**
	 * A lit pixel of the screen.
	 *
	 * @param x its column, 15 on the left facing the table
	 * @param y its row, 0 towards the player
	 * @param color its colour, as 0xRRGGBB
	 */
	public record Pixel(int x, int y, int color) {
	}

	/**
	 * The pixels a block's screen lights.
	 *
	 * @param left the left half facing the table: voie 1
	 * @param right the right half: voie 2 or the Master
	 * @return the lit pixels
	 */
	public static List<Pixel> of(Half left, Half right) {
		List<Pixel> pixels = new ArrayList<>();
		half(pixels, LEFT_METER, left);
		half(pixels, RIGHT_METER, right);
		return pixels;
	}

	/** Lights half a screen, whose meter starts at column {@code x}. */
	private static void half(List<Pixel> pixels, int x, Half half) {
		switch (half) {
			case Voie(VoieSettings settings, float peak) -> {
				curve(pixels, x + CURVE_OFFSET, settings);
				meter(pixels, x + 1, peak);
				meter(pixels, x, peak);
			}
			case Master(float left, float right) -> {
				meter(pixels, x + 1, left);
				meter(pixels, x, right);
			}
		}
	}

	private static void meter(List<Pixel> pixels, int x, float peak) {
		for (int segment = 0; segment < MeterScale.lit(peak, SEGMENTS); segment++) {
			int color = segment < GREEN_SEGMENTS ? GREEN : segment < YELLOW_SEGMENTS ? YELLOW : RED;
			pixels.add(new Pixel(x, METER_ROW + segment, color));
		}
	}

	private static void curve(List<Pixel> pixels, int x, VoieSettings settings) {
		EqCurve curve = new EqCurve(settings);
		pixels.add(new Pixel(x + 2, row(curve.strongest(EqBand.MIN_HZ, MIDS_HZ)), CURVE));
		pixels.add(new Pixel(x + 1, row(curve.strongest(MIDS_HZ, HIGHS_HZ)), CURVE));
		pixels.add(new Pixel(x, row(curve.strongest(HIGHS_HZ, EqBand.MAX_HZ)), CURVE));
	}

	private static int row(double db) {
		double shown = Math.clamp(db, -VoieSettings.MAX_EQ, VoieSettings.MAX_EQ);
		return FLAT_ROW + (int) Math.round(shown * CURVE_ROWS / VoieSettings.MAX_EQ);
	}
}
