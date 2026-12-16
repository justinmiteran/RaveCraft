package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.audio.mix.MixSignal.Bus;
import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import com.ravecraft.mod.core.cable.Hop;
import com.ravecraft.mod.core.cable.HopOut;
import com.ravecraft.mod.core.mixer.MatrixSettings;
import com.ravecraft.mod.core.mixer.OutputProcessing;
import com.ravecraft.mod.core.mixer.PeakHold;
import com.ravecraft.mod.core.mixer.ReverbType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * An output of a table as it plays: the sum of its crossings, with the table's reverb of what they send when it is a
 * Master side, then its equalizer and its limiter; a Matrix sums
 * other outputs of its table instead. Each block is rendered once, however many signals read it.
 */
final class BusRender implements SignalRender {
	private final List<StripRender> strips = new ArrayList<>();
	private final List<SourceRender> sources = new ArrayList<>();
	private final double sampleRate;
	private final TableMix.Taps taps;
	private final PeakHold tap;
	private final @Nullable MixerReverb reverb;
	private final EqBands equalizer;
	private final float[] sum;
	private final float[] send;
	private final float[] wet;
	/** What it sums, as last wired. */
	private Bus signal;
	private ReverbType type = ReverbType.ROOM;
	private MatrixSettings matrix = MatrixSettings.DEFAULT;
	private OutputProcessing processing = OutputProcessing.DEFAULT;
	private @Nullable LimiterRender limiter;
	private long mixed = -1;
	private long rendered = -1;

	/**
	 * A bus that sums nothing yet.
	 *
	 * @param signal what it will sum
	 * @param sampleRate the sample rate, in hertz
	 * @param blockSamples the samples of a block
	 * @param taps the meters to feed
	 */
	BusRender(Bus signal, double sampleRate, int blockSamples, TableMix.Taps taps) {
		this.signal = signal;
		this.sampleRate = sampleRate;
		this.taps = taps;
		this.tap = taps.out(signal.key());
		HopOut out = signal.key().out();
		this.reverb = out == HopOut.AUX || out.isMatrix() ? null : new MixerReverb(sampleRate, out == HopOut.MASTER_R);
		this.equalizer = new EqBands(sampleRate);
		this.sum = new float[blockSamples];
		this.send = new float[blockSamples];
		this.wet = new float[blockSamples];
	}

	/** What it sums, as last wired. */
	Bus signal() {
		return signal;
	}

	/** The treatments of its output, as last read. */
	OutputProcessing processing() {
		return processing;
	}

	/** Follows the limiter of its output. */
	void limiter(LimiterRender next) {
		limiter = next;
	}

	/** The table output it plays. */
	BusKey key() {
		return signal.key();
	}

	/**
	 * Sums other crossings: those already there keep playing, the others leave.
	 *
	 * @param next what it sums now, on the same output
	 * @param wanted its crossings, as they render
	 */
	void wire(Bus next, List<Entry> wanted) {
		signal = next;
		List<StripRender> left = new ArrayList<>(strips);
		for (Entry entry : wanted) {
			StripRender strip = left.stream().filter(each -> each.plays(entry.hop(), entry.from())).findFirst()
					.orElseGet(() -> add(entry));
			left.remove(strip);
			strip.sidechain(entry.sidechain());
		}
		left.forEach(StripRender::leave);
	}

	/**
	 * Takes other outputs of its table, for a Matrix: those already there keep playing, the others leave.
	 *
	 * @param wanted what it takes now; two may be the Master while the sessions do not all see the table's last change
	 */
	void take(List<Tapped> wanted) {
		List<SourceRender> left = new ArrayList<>(sources);
		for (Tapped tapped : wanted) {
			if (!left.removeIf(source -> source.plays(tapped.aux(), tapped.bus()))) {
				sources.add(new SourceRender(tapped.aux(), tapped.bus(), sum.length));
			}
		}
		left.forEach(SourceRender::leave);
	}

	private StripRender add(Entry entry) {
		StripRender strip = new StripRender(entry.hop(), entry.from(), sampleRate, sum.length, taps.voie(entry.hop()));
		strips.add(strip);
		return strip;
	}

	@Override
	public void read(long block, TableMix.Input input, float[] out) {
		if (rendered != block) {
			// Marked first: a crossing that fades out after cables were swapped may lead back here for its last block.
			// It then reads a sum not finished yet rather than rendering forever.
			rendered = block;
			limit(mixed(block, input), block, input);
			tap.raise((float) (Peaks.of(sum) * input.unit()));
		}
		System.arraycopy(sum, 0, out, 0, sum.length);
	}

	/**
	 * The block before its limiter. It is the bus's own array, limited in place once {@link #read}: only the limiter reads it.
	 *
	 * @param block the number of the block
	 * @param input the streams and settings of this block
	 * @return its samples
	 */
	float[] mixed(long block, TableMix.Input input) {
		if (mixed != block) {
			mixed = block;
			render(block, input);
		}
		return sum;
	}

	private void limit(float[] samples, long block, TableMix.Input input) {
		float[] gains = limiter == null ? null : limiter.gains(block, input);
		if (gains != null) {
			Dynamics.apply(gains, samples, samples.length);
		}
	}

	/** Sums every strip into {@link #sum}, the reverb of their sends on top, then equalizes it. */
	private void render(long block, TableMix.Input input) {
		Arrays.fill(sum, 0f);
		Arrays.fill(send, 0f);
		// Indexed, from the end: no allocation, and a crossing that faded out is removed on the way.
		for (int i = strips.size() - 1; i >= 0; i--) {
			StripRender strip = strips.get(i);
			if (strip.render(block, input, sum, send)) {
				type = strip.reverb();
				processing = strip.processing();
			} else {
				strips.remove(i);
			}
		}
		if (!sources.isEmpty()) {
			addSources(block, input);
		}
		if (reverb != null) {
			addReverb(reverb);
		}
		equalizer.apply(sum, sum.length, processing.bands());
	}

	private void addSources(long block, TableMix.Input input) {
		MatrixSettings read = input.matrix(signal.key());
		matrix = read == null ? matrix : read;
		for (int i = sources.size() - 1; i >= 0; i--) {
			if (!sources.get(i).render(block, input, matrix, sum)) {
				sources.remove(i);
			}
		}
	}

	/** Adds the reverb of the sends. It always runs, so that its tail fades out naturally when they close. */
	// shortcut: runs even when nothing was ever sent to it; skip it once silent if the CPU cost shows
	private void addReverb(MixerReverb on) {
		on.process(send, wet, sum.length, type);
		for (int i = 0; i < sum.length; i++) {
			sum[i] += wet[i];
		}
	}

	/**
	 * An output a Matrix takes.
	 *
	 * @param aux its Aux in the table, -1 for the Master
	 * @param bus that output, as it renders
	 */
	record Tapped(int aux, BusRender bus) {
	}

	/**
	 * A crossing to sum.
	 *
	 * @param hop the crossing
	 * @param from the signal that enters it
	 * @param sidechain the gate and compressor of the voie it enters
	 */
	record Entry(Hop hop, SignalRender from, SidechainRender sidechain) {
	}
}
