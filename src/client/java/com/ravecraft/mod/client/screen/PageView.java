package com.ravecraft.mod.client.screen;

import java.util.EnumMap;
import java.util.Map;

/** What the pages of the digital mixer keep while the screen makes its controls again. */
final class PageView {
	private final Map<StripPage, Integer> groups = new EnumMap<>(StripPage.class);
	private int band;

	/** The equalizer band the wheels set, from 0. */
	int band() {
		return band;
	}

	/** Gives the wheels another band. */
	void band(int next) {
		band = next;
	}

	/** The group of bars the wheels set on a page, from 0; the table may no longer have it. */
	int group(StripPage page) {
		return groups.getOrDefault(page, 0);
	}

	/** Gives the wheels of a page another group of bars. */
	void group(StripPage page, int next) {
		groups.put(page, next);
	}
}
