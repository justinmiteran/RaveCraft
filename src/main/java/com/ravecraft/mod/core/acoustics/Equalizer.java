package com.ravecraft.mod.core.acoustics;

import com.ravecraft.mod.core.audio.dsp.CutFilter;
import com.ravecraft.mod.core.audio.dsp.Shelf;
import org.jspecify.annotations.Nullable;

/**
 * The tone of a device: its bass shelf ({@link Shelf}) and the band it plays ({@link CutFilter}), applied to mono PCM
 * before it reaches OpenAL. Keeps its state between calls, so consecutive blocks join without clicks. Not thread-safe:
 * one per stream.
 */
public final class Equalizer {
	private final Shelf shelf;
	private final @Nullable CutFilter lowCut;
	private final @Nullable CutFilter highCut;

	/**
	 * Creates the filter of a device.
	 *
	 * @param sampleRate the stream's sample rate in hertz
	 * @param profile the device's data sheet; its zero gain and zero cuts leave the signal untouched
	 */
	public Equalizer(double sampleRate, DeviceProfile profile) {
		shelf = Shelf.low(sampleRate, profile.bassCutHz());
		shelf.gainDb(profile.bassCutDb());
		lowCut = profile.lowCutHz() > 0 ? CutFilter.low(sampleRate, profile.lowCutHz()) : null;
		highCut = profile.highCutHz() > 0 ? CutFilter.high(sampleRate, profile.highCutHz()) : null;
	}

	/**
	 * Filters the first {@code count} samples in place; the output stays within [−1, 1].
	 *
	 * @param samples the samples to filter
	 * @param count how many samples to filter
	 */
	public void process(float[] samples, int count) {
		for (int i = 0; i < count; i++) {
			double sample = shelf.next(samples[i]);
			if (lowCut != null) {
				sample = lowCut.next(sample);
			}
			if (highCut != null) {
				sample = highCut.next(sample);
			}
			samples[i] = (float) Math.clamp(sample, -1.0, 1.0);
		}
	}
}
