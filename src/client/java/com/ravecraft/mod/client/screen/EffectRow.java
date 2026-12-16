package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.AmpFader;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.IntFunction;

/**
 * The knobs of a table's effects on a page: one row, or two when the table has more effects than a row holds.
 *
 * @param pitch the width of a knob's cell
 * @param one the row's top when there is one
 * @param first the first row's top when there are two
 * @param second the second row's top
 */
record EffectRow(int pitch, int one, int first, int second) {
	/** The left edge of the rows, in the page's panel. */
	static final int X = 10;
	private static final int ROW = 8;
	private static final int PITCH = 46;
	/** Past this many knobs in a row, they close up to fit the panel. */
	private static final int WIDE = 6;
	private static final int CLOSE_PITCH = 35;

	/** The width of a knob's cell, for a page whose fullest row has {@code most} knobs. */
	static int pitch(int most) {
		return most > WIDE ? CLOSE_PITCH : PITCH;
	}

	/**
	 * The control of how much of an effect a strip sends or plays.
	 *
	 * @param key its text key, whose first argument is the effect's number
	 * @param effect the effect, across the table
	 * @param levels the strip's levels, one per effect
	 * @param with the strip with another level
	 * @param <T> the strip's settings
	 * @return the control
	 */
	static <T> PageKnobs.Control<T> level(String key, int effect, Function<T, List<Integer>> levels,
			BiFunction<T, Integer, T> with) {
		return new PageKnobs.Control<>(key, VoieStrip.VIOLET, AmpFader.Scale.DB,
				db -> new Object[] {effect + 1, MixerText.db(db)}, strip -> levels.apply(strip).get(effect), with);
	}

	/** Puts one knob per effect of the table in a page. */
	void put(PageKnobs knobs, int effects, IntFunction<PageKnobs.Maker> knob) {
		for (int effect = 0; effect < effects; effect++) {
			int y = effects <= ROW ? one : effect < ROW ? first : second;
			knobs.put(MixerText.text("label.effect", effect + 1), knob.apply(effect), X + effect % ROW * pitch, y, pitch);
		}
	}
}
