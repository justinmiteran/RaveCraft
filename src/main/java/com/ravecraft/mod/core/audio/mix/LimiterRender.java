package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.mixer.Limiter;
import com.ravecraft.mod.core.mixer.VoieGauge;
import java.util.Arrays;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The limiter of an output as it plays: one for both Master sides, which get the same gain, so that the stereo image does
 * not move.
 */
final class LimiterRender {
	private final PeakLimiter limiter;
	private final VoieGauge gauge;
	private final float[] peaks;
	private final float[] gains;
	private List<BusRender> buses = List.of();
	private long rendered = -1;
	private boolean idle = true;

	/**
	 * A limiter that holds nothing yet.
	 *
	 * @param sampleRate the sample rate, in hertz
	 * @param blockSamples the samples of a block
	 * @param gauge what shows its work
	 */
	LimiterRender(double sampleRate, int blockSamples, VoieGauge gauge) {
		this.limiter = new PeakLimiter(sampleRate);
		this.gauge = gauge;
		this.peaks = new float[blockSamples];
		this.gains = new float[blockSamples];
	}

	/** Holds these buses, at least one. */
	void wire(List<BusRender> holds) {
		buses = List.copyOf(holds);
	}

	/**
	 * The gain of each sample of a block, computed once however many buses ask.
	 *
	 * @param block the number of the block
	 * @param input the streams and settings of this block
	 * @return the gains, or null when the limiter is off
	 */
	float @Nullable [] gains(long block, TableMix.Input input) {
		if (rendered != block) {
			// Marked first, as in BusRender: a crossing that fades out may lead back here.
			rendered = block;
			render(block, input);
		}
		return idle ? null : gains;
	}

	/** Computes the gains of a block from the loudest of the buses at each sample. */
	private void render(long block, TableMix.Input input) {
		Arrays.fill(peaks, 0f);
		// Indexed, not an iterator: no allocation on the audio thread.
		for (int b = 0; b < buses.size(); b++) {
			float[] mixed = buses.get(b).mixed(block, input);
			for (int i = 0; i < peaks.length; i++) {
				peaks[i] = Math.max(peaks[i], Math.abs(mixed[i]));
			}
		}
		Limiter with = buses.getFirst().processing().limiter();
		idle = limiter.idle(with);
		if (idle) {
			gauge.set(0, false);
			return;
		}
		limiter.gains(peaks, peaks.length, with, input.unit(), gains);
		gauge.set((float) limiter.reductionDb(), false);
	}
}
