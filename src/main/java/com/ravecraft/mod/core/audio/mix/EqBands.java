package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.audio.dsp.Biquad;
import com.ravecraft.mod.core.mixer.EqBand;
import com.ravecraft.mod.core.mixer.EqCurve;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import java.util.Arrays;
import java.util.List;

/**
 * The digital mixer's four-band equalizer, on one signal. A moved knob never clicks: each band glides to its new curve. Keeps
 * its state between calls. Not thread-safe: one per signal.
 */
final class EqBands {
	private final Biquad[] filters = new Biquad[VoieProcessing.BANDS];

	/** A flat equalizer, at {@code sampleRate} hertz. */
	EqBands(double sampleRate) {
		Arrays.setAll(filters, i -> new Biquad(sampleRate));
	}

	/**
	 * Filters a block in place; a flat band costs nothing.
	 *
	 * @param samples the mono samples
	 * @param count how many to process
	 * @param bands the settings, one per band
	 */
	void apply(float[] samples, int count, List<EqBand> bands) {
		for (int band = 0; band < filters.length; band++) {
			Biquad filter = filters[band];
			EqCurve.aim(filter, band, bands.get(band), count);
			if (!filter.idle()) {
				run(filter, samples, count);
			}
		}
	}

	private static void run(Biquad filter, float[] samples, int count) {
		for (int i = 0; i < count; i++) {
			samples[i] = (float) filter.next(samples[i]);
		}
	}
}
