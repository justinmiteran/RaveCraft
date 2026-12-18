package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.core.mixer.TapTempo;
import java.util.List;

/** What the effects page keeps while the screen rebuilds it: the pair of effects shown, and the taps on each of them. */
final class EffectsView {
	/** The effects side by side on the page. */
	static final int SIDES = 2;

	private int pair;
	private List<TapTempo> taps = fresh();

	private static List<TapTempo> fresh() {
		return List.of(new TapTempo(), new TapTempo());
	}

	/** How many pairs the table has. */
	static int pairs(MixerTable table) {
		return table.effects() / SIDES;
	}

	/** The pair shown, from 0; the last one when the table lost blocks. */
	int pair(MixerTable table) {
		show(Math.min(pair, pairs(table) - 1));
		return pair;
	}

	/** Shows another pair, whose taps start afresh. */
	void show(int next) {
		if (next != pair) {
			pair = next;
			taps = fresh();
		}
	}

	/** The taps on an effect of the pair. */
	TapTempo taps(int side) {
		return taps.get(side);
	}
}
