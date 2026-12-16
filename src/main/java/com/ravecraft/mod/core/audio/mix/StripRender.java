package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.cable.Hop;
import com.ravecraft.mod.core.cable.HopOut;
import com.ravecraft.mod.core.mixer.OutputProcessing;
import com.ravecraft.mod.core.mixer.PeakHold;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/**
 * One crossing of a table as it plays: its filters, its voie's gate and compressor, its gains and its meter. It fades in over its first block, and
 * out over one block once it leaves.
 */
final class StripRender {
	private final Hop hop;
	private final SignalRender from;
	private final HopChain chain;
	private final GainRamp dry = new GainRamp();
	/** Its send to each effect of the table. */
	private GainRamp[] sent = {};
	private final PeakHold tap;
	private final float[] samples;
	/** The settings last read, kept while its block is unloaded. */
	private HopSettings settings = HopSettings.DEFAULT;
	private boolean leaving;
	private @Nullable SidechainRender sidechain;

	/**
	 * A crossing that starts silent.
	 *
	 * @param hop the crossing
	 * @param from the signal that enters it
	 * @param sampleRate the sample rate, in hertz
	 * @param blockSamples the samples of a block
	 * @param tap the meter of the voie it enters
	 */
	StripRender(Hop hop, SignalRender from, double sampleRate, int blockSamples, PeakHold tap) {
		this.hop = hop;
		this.from = from;
		this.chain = new HopChain(sampleRate);
		this.tap = tap;
		this.samples = new float[blockSamples];
	}

	/** Whether it plays this crossing of this signal, and was not told to leave. */
	boolean plays(Hop crossing, SignalRender signal) {
		return !leaving && hop.equals(crossing) && from.equals(signal);
	}

	/** Follows the gate and the compressor of its voie. */
	void sidechain(SidechainRender next) {
		sidechain = next;
	}

	/** Its next block is its last. */
	void leave() {
		leaving = true;
	}

	/**
	 * Adds a block to the bus it ends on.
	 *
	 * @param block the number of the block
	 * @param input the streams and settings of this block
	 * @param bus where its signal is added, after the fader
	 * @param effects the effects of that bus, which it sends to
	 * @return whether it plays on after this block
	 */
	boolean render(long block, TableMix.Input input, float[] bus, EffectRack effects) {
		HopSettings read = input.settings(hop);
		settings = read == null ? settings : read;
		int count = samples.length;
		from.read(block, input, samples);
		chain.input(samples, count, settings.voie());
		float[] gains = sidechain == null ? null : sidechain.gains(block, input);
		if (gains != null) {
			Dynamics.apply(gains, samples, count);
		}
		chain.equalize(samples, count, settings.voie());
		tap.raise((float) (Peaks.of(samples) * HopGain.fader(settings.voie()) * input.unit()));
		double gain = HopGain.of(settings.voie(), hop, settings.aux(), settings.master());
		dry.addTo(samples, bus, count, leaving ? 0 : gain);
		send(effects);
		return !leaving;
	}

	/** Sends the block to every effect that gets some of it. */
	// shortcut: when the table grows, its effects change number a tick before or after the sends do, so a send may
	// feed its neighbour for that tick; number both in one packet if it is ever heard
	private void send(EffectRack effects) {
		int known = sent.length;
		if (known < effects.size()) {
			sent = Arrays.copyOf(sent, effects.size());
			Arrays.setAll(sent, i -> i < known ? sent[i] : new GainRamp());
		}
		for (int i = 0; i < effects.size(); i++) {
			double gain = leaving ? 0 : HopGain.effect(settings, hop, i, effects.returnDb(i));
			if (gain > 0 || sent[i].value() > 0) {
				sent[i].addTo(samples, effects.send(i), samples.length, gain);
			}
		}
	}

	/** The treatments of the output it leaves by, as last read. */
	OutputProcessing processing() {
		return hop.out() == HopOut.AUX ? settings.aux().processing() : settings.master().processing();
	}
}
