package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.mixer.VoieGauge;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The gate and the compressor of one voie as it plays: they listen to everything that enters it, both sides together, and
 * give the same gain to each of its crossings, so the sum is treated as one signal and its stereo image does not move.
 */
final class SidechainRender {
	private static final int SIDES = 2;

	private final Dynamics dynamics;
	private final VoieGauge gauge;
	private final HopChain[] chains = new HopChain[SIDES];
	private final float[] read;
	private final float[] sum;
	private final float[] peaks;
	private final float[] gains;
	/** Any crossing of the voie: they all read the same voie's settings. */
	private Hop hop;
	private List<Source> sources = List.of();
	/** The settings last read, kept while its block is unloaded. */
	private VoieSettings settings = VoieSettings.DEFAULT;
	private long rendered = -1;
	private boolean idle = true;

	/**
	 * A signal that enters the voie.
	 *
	 * @param side the side it enters by: 0 for left, 1 for right
	 * @param from the signal
	 */
	record Source(int side, SignalRender from) {
	}

	/**
	 * A voie nothing enters yet.
	 *
	 * @param hop a crossing of the voie
	 * @param sampleRate the sample rate, in hertz
	 * @param blockSamples the samples of a block
	 * @param gauge what shows its work
	 */
	SidechainRender(Hop hop, double sampleRate, int blockSamples, VoieGauge gauge) {
		this.hop = hop;
		this.dynamics = new Dynamics(sampleRate);
		this.gauge = gauge;
		Arrays.setAll(chains, side -> new HopChain(sampleRate));
		this.read = new float[blockSamples];
		this.sum = new float[blockSamples];
		this.peaks = new float[blockSamples];
		this.gains = new float[blockSamples];
	}

	/** Listens to other signals, each told once, entering by {@code crossing} and others of the same voie. */
	void wire(Hop crossing, Collection<Source> entering) {
		hop = crossing;
		sources = List.copyOf(entering);
	}

	/**
	 * The gain of each sample of a block, computed once however many crossings ask.
	 *
	 * @param block the number of the block
	 * @param input the streams and settings of this block
	 * @return the gains, or null when the voie is neither gated nor compressed
	 */
	float @Nullable [] gains(long block, TableMix.Input input) {
		if (rendered != block) {
			rendered = block;
			render(block, input);
		}
		return idle ? null : gains;
	}

	/** Follows the settings of this block, and computes the gains unless both are off. */
	private void render(long block, TableMix.Input input) {
		HopSettings now = input.settings(hop);
		settings = now == null ? settings : now.voie();
		VoieProcessing with = settings.processing();
		idle = dynamics.idle(with);
		if (idle) {
			gauge.set(0, false);
			return;
		}
		Arrays.fill(peaks, 0f);
		for (int side = 0; side < SIDES; side++) {
			listen(side, block, input);
		}
		dynamics.gains(peaks, peaks.length, with, input.unit(), gains);
		gauge.set((float) dynamics.reductionDb(), dynamics.open());
	}

	/** Raises {@link #peaks} to what enters a side, summed and as the gate hears it. */
	private void listen(int side, long block, TableMix.Input input) {
		Arrays.fill(sum, 0f);
		// Indexed, not an iterator: no allocation on the audio thread.
		for (int s = 0; s < sources.size(); s++) {
			Source source = sources.get(s);
			if (source.side() == side) {
				source.from().read(block, input, read);
				add(read, sum);
			}
		}
		chains[side].input(sum, sum.length, settings);
		for (int i = 0; i < sum.length; i++) {
			peaks[i] = Math.max(peaks[i], Math.abs(sum[i]));
		}
	}

	private static void add(float[] from, float[] into) {
		for (int i = 0; i < into.length; i++) {
			into[i] += from[i];
		}
	}
}
