package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.core.mixer.TableStrip;
import com.ravecraft.mod.core.mixer.TapTempo;
import java.util.EnumMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** What the pages of the digital mixer keep while the screen makes its controls again. */
final class PageView {
	private final Map<StripPage, Integer> groups = new EnumMap<>(StripPage.class);
	private int band;
	private TapTempo taps = new TapTempo();
	private @Nullable TableStrip tapped;

	/** The equalizer band the wheels set, from 0. */
	int band() {
		return band;
	}

	/** Gives the wheels another band. */
	void band(int next) {
		band = next;
	}

	/** The taps on an effect, which start afresh when another one is asked for. */
	TapTempo taps(TableStrip effect) {
		if (!effect.equals(tapped)) {
			tapped = effect;
			taps = new TapTempo();
		}
		return taps;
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
