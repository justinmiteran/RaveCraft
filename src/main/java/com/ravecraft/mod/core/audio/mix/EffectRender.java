package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.mixer.EffectKind;
import com.ravecraft.mod.core.mixer.EffectSettings;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/**
 * One effect as one output plays it: what is sent to it, and the reverb or the delay of that. It makes their buffers
 * the first time something is sent to it, and sleeps once it has been silent for longer than any echo. Not thread-safe.
 */
final class EffectRender {
	/** Below this a block is silent: 120 dB down. */
	private static final float SILENT = 1e-6f;
	private static final double MS = 1_000;

	private final double sampleRate;
	private final boolean right;
	private final float[] send;
	private final float[] wet;
	private EffectReturn plays;
	/** The kind of the last block. */
	private EffectKind kind;
	private @Nullable MixerReverb reverb;
	private @Nullable DelayLine delay;
	private boolean awake;
	/** How many samples it has been silent for. */
	private int silence;

	/**
	 * An effect at rest.
	 *
	 * @param plays what it plays
	 * @param sampleRate the sample rate, in hertz
	 * @param blockSamples the samples of a block
	 * @param right whether the output is a right side
	 */
	EffectRender(EffectReturn plays, double sampleRate, int blockSamples, boolean right) {
		this.plays = plays;
		this.kind = plays.effect().kind();
		this.sampleRate = sampleRate;
		this.right = right;
		this.send = new float[blockSamples];
		this.wet = new float[blockSamples];
	}

	/** What it plays, as last read. */
	EffectReturn plays() {
		return plays;
	}

	/** Takes other settings of the same effect. */
	void plays(EffectReturn next) {
		plays = next;
	}

	/** Where the block to play is added. */
	float[] send() {
		return send;
	}

	/**
	 * Adds a block of the effect, and empties what was sent to it.
	 *
	 * @param sum where it is added
	 * @param leaving whether this block is its last: it fades out
	 */
	void addTo(float[] sum, boolean leaving) {
		boolean fed = Peaks.of(send) > SILENT;
		awake |= fed;
		EffectKind next = plays.effect().kind();
		if (awake) {
			float loudest = 0;
			if (kind != next) {
				loudest = run(kind, sum, 1, 0);
				clear(kind);
				fade(send, 0, 1);
			}
			loudest = Math.max(loudest, run(next, sum, 1, leaving ? 0 : 1));
			rest(fed || loudest > SILENT);
		}
		kind = next;
		Arrays.fill(send, 0f);
	}

	/** Runs the send through one kind and adds it, its gain moving from one value to another. */
	private float run(EffectKind as, float[] sum, float from, float to) {
		EffectSettings with = plays.effect();
		switch (as) {
			case REVERB -> reverb().process(send, wet, send.length, with.reverb());
			case DELAY -> delay().process(send, wet, send.length, with.timeMs(), with.repeats());
		}
		float loudest = Peaks.of(wet);
		if (from != to) {
			fade(wet, from, to);
		}
		for (int i = 0; i < sum.length; i++) {
			sum[i] += wet[i];
		}
		return loudest;
	}

	private static void fade(float[] samples, float from, float to) {
		float step = (to - from) / (samples.length - 1);
		for (int i = 0; i < samples.length; i++) {
			samples[i] *= from + step * i;
		}
	}

	/** Falls asleep after a silence longer than any echo, forgetting what is left under it. */
	private void rest(boolean heard) {
		silence = heard ? 0 : silence + send.length;
		if (silence > EffectSettings.MAX_TIME * sampleRate / MS) {
			awake = false;
			silence = 0;
			clear(plays.effect().kind());
		}
	}

	private void clear(EffectKind left) {
		switch (left) {
			case REVERB -> reverb().clear();
			case DELAY -> delay().clear();
		}
	}

	private MixerReverb reverb() {
		if (reverb == null) {
			reverb = new MixerReverb(sampleRate, right);
		}
		return reverb;
	}

	private DelayLine delay() {
		if (delay == null) {
			delay = new DelayLine(sampleRate);
		}
		return delay;
	}
}
