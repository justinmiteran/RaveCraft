package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.cable.Hop;
import com.ravecraft.mod.core.cable.HopOut;
import com.ravecraft.mod.core.mixer.OutputProcessing;
import com.ravecraft.mod.core.mixer.PeakHold;
import java.util.ArrayList;
import java.util.List;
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
	/** The effects it sends to, and its send to each: a send belongs to its effect, whose number may change. */
	private List<EffectRender> fed = List.of();
	private List<GainRamp> sent = List.of();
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
	// shortcut: the effects and the sends of a table that changes are read from two maps, so a send may feed its
	// neighbour for one block, without a click; publish both together if it is ever heard
	private void send(EffectRack effects) {
		if (fed != effects.playing()) {
			follow(effects.playing());
		}
		for (int i = 0; i < fed.size(); i++) {
			EffectRender effect = fed.get(i);
			double gain = leaving ? 0 : HopGain.effect(settings, hop, i, effect.plays().returnDb());
			send(effect, sent.get(i), gain);
		}
	}

	private void send(EffectRender effect, GainRamp ramp, double gain) {
		if (gain > 0 || ramp.value() > 0) {
			ramp.addTo(samples, effect.send(), samples.length, gain);
		}
	}

	/** Takes other effects: the send to one already there moves with it, the others fade out over this block. */
	private void follow(List<EffectRender> next) {
		List<GainRamp> ramps = new ArrayList<>();
		for (EffectRender effect : next) {
			int at = fed.indexOf(effect);
			ramps.add(at < 0 ? new GainRamp() : sent.get(at));
		}
		for (int i = 0; i < fed.size(); i++) {
			if (!next.contains(fed.get(i))) {
				send(fed.get(i), sent.get(i), 0);
			}
		}
		fed = next;
		sent = ramps;
	}

	/** The treatments of the output it leaves by, as last read. */
	OutputProcessing processing() {
		return hop.out() == HopOut.AUX ? settings.aux().processing() : settings.master().processing();
	}
}
