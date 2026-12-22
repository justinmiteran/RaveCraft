package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.core.mixer.EqBand;
import com.ravecraft.mod.core.mixer.EqCurve;
import com.ravecraft.mod.core.mixer.OutputProcessing;
import com.ravecraft.mod.core.mixer.TableStrip;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * The equalizer a page edits: where a strip's settings keep its bands, and the curve they draw.
 *
 * @param settings the strip's settings
 * @param bands their bands
 * @param with the settings with one of their bands replaced
 * @param curve what they do to the sound
 * @param <T> the settings
 */
record BandTarget<T>(PageTarget<T> settings, Function<T, List<EqBand>> bands, WithBand<T> with,
		Function<T, EqCurve> curve) {
	/** Settings with one of their bands replaced. */
	@FunctionalInterface
	interface WithBand<T> {
		T with(T now, int band, EqBand value);
	}

	/** The equalizer of a voie, whose curve shows its low cut too. */
	static BandTarget<VoieSettings> voie(MixerTable table, TableStrip strip) {
		int voie = strip.index();
		return new BandTarget<>(
				new PageTarget<>(() -> table.voie(voie), now -> table.setVoie(voie, now), MixerText.strip(strip)),
				now -> now.processing().bands(),
				(now, band, value) -> now.withProcessing(now.processing().withBand(band, value)), EqCurve::new);
	}

	/** The equalizer of an Aux or of the Master. */
	static BandTarget<OutputProcessing> output(MixerTable table, TableStrip strip) {
		return new BandTarget<>(PageTarget.output(table, strip), OutputProcessing::bands, OutputProcessing::withBand,
				now -> new EqCurve(now.bands()));
	}

	/** A band of some settings. */
	EqBand band(T now, int i) {
		return bands.apply(now).get(i);
	}

	/** Some settings with a band changed. */
	T change(T now, int i, UnaryOperator<EqBand> change) {
		return with.with(now, i, change.apply(band(now, i)));
	}
}
