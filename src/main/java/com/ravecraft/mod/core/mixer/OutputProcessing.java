package com.ravecraft.mod.core.mixer;

import com.ravecraft.mod.core.dsp.Limiter;
import java.util.List;

/**
 * What only a digital mixer does to an output, the Master or an Aux. Fresh, it changes nothing: so it stays on an analog
 * one.
 *
 * @param bands the equalizer, with the bands of a voie's
 * @param limiter the limiter, after the equalizer
 */
public record OutputProcessing(List<EqBand> bands, Limiter limiter) {
	/** An output not treated. */
	public static final OutputProcessing DEFAULT = new OutputProcessing(List.of(), Limiter.DEFAULT);

	/** Pads or cuts the bands. */
	public OutputProcessing {
		bands = VoieProcessing.fitBands(bands);
	}

	/**
	 * These settings with one band replaced.
	 *
	 * @param index the band, from 0; ignored when out of range
	 * @param value the band
	 * @return the new settings
	 */
	public OutputProcessing withBand(int index, EqBand value) {
		return new OutputProcessing(VoieProcessing.replaceBand(bands, index, value), limiter);
	}

	/**
	 * These settings with another limiter.
	 *
	 * @param value the limiter
	 * @return the new settings
	 */
	public OutputProcessing withLimiter(Limiter value) {
		return new OutputProcessing(bands, value);
	}
}
