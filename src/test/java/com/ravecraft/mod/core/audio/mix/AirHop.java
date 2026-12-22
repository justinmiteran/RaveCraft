package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.cable.Hop;
import com.ravecraft.mod.core.cable.HopOut;

/** One crossing of one path, with a reverb of its own. */
final class AirHop {
	final Hop hop;
	final HopChain chain = new HopChain(MixRig.RATE);
	final GainRamp dry = new GainRamp();
	final GainRamp sent = new GainRamp();
	final MixerReverb reverb = new MixerReverb(MixRig.RATE, false);

	AirHop(Hop hop) {
		this.hop = hop;
	}

	void process(float[] samples, HopSettings with) {
		chain.filter(samples, MixRig.N, with.voie());
		float[] send = samples.clone();
		float[] wet = new float[MixRig.N];
		dry.apply(samples, MixRig.N, HopGain.of(with.voie(), hop, with.aux(), with.master()));
		if (hop.out() != HopOut.AUX) {
			sent.apply(send, MixRig.N, HopGain.effect(with, hop, 0, with.master().returnDb()));
			reverb.process(send, wet, MixRig.N, with.master().reverb());
		}
		for (int i = 0; i < MixRig.N; i++) {
			samples[i] += wet[i];
		}
	}
}
