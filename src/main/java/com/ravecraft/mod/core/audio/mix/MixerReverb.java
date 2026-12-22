package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.mixer.ReverbType;
import java.util.Arrays;

/**
 * The reverb of a table, one side of it: a Freeverb (eight damped feedback combs in parallel, then
 * four allpasses in series) behind a short pre-delay. Mono in, the wet signal out. Its buffers are made once, so
 * switching the reverb's type never allocates. Not thread-safe: one per output.
 */
public final class MixerReverb {
	/** Below this a sample is silence, far under 16-bit resolution (3e-5). */
	private static final float SILENT = 1e-20f;
	private static final double TUNED_RATE = 44_100;
	private static final int[] COMBS = {1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617};
	private static final double LOOP_SECONDS = Arrays.stream(COMBS).average().orElseThrow() / TUNED_RATE;
	private static final int[] ALLPASSES = {556, 441, 341, 225};
	private static final int SPREAD = 23;
	private static final float ALLPASS_FEEDBACK = 0.5f;
	private static final float INPUT_GAIN = 0.015f;
	private static final float WET = 1.0f;
	private static final double MS = 1_000;

	private final Comb[] combs = new Comb[COMBS.length];
	private final Allpass[] allpasses = new Allpass[ALLPASSES.length];
	private final float[] preDelay;
	private final double sampleRate;
	private int preAt;

	/**
	 * A reverb at rest.
	 *
	 * @param sampleRate the stream's sample rate, in hertz
	 * @param right whether this is the right side, whose lines are a little longer so both sides differ
	 */
	public MixerReverb(double sampleRate, boolean right) {
		this.sampleRate = sampleRate;
		double scale = sampleRate / TUNED_RATE;
		int spread = right ? SPREAD : 0;
		for (int i = 0; i < COMBS.length; i++) {
			combs[i] = new Comb((int) Math.round((COMBS[i] + spread) * scale));
		}
		for (int i = 0; i < ALLPASSES.length; i++) {
			allpasses[i] = new Allpass((int) Math.round((ALLPASSES[i] + spread) * scale));
		}
		double longest = 0;
		for (ReverbType type : ReverbType.values()) {
			longest = Math.max(longest, Shape.of(type).preDelayMs());
		}
		preDelay = new float[(int) Math.ceil(longest * sampleRate / MS) + 1];
	}

	/**
	 * Runs a block through the reverb.
	 *
	 * @param in the dry signal, read only
	 * @param out where the wet signal is written
	 * @param count how many samples
	 * @param type the reverb
	 */
	public void process(float[] in, float[] out, int count, ReverbType type) {
		Shape shape = Shape.of(type);
		int delay = (int) Math.round(shape.preDelayMs() * sampleRate / MS);
		for (int i = 0; i < count; i++) {
			preDelay[preAt] = in[i];
			float x = preDelay[Math.floorMod(preAt - delay, preDelay.length)] * INPUT_GAIN;
			preAt = (preAt + 1) % preDelay.length;
			float wet = 0;
			for (Comb comb : combs) {
				wet += comb.next(x, shape.feedback(), shape.damping());
			}
			for (Allpass allpass : allpasses) {
				wet = allpass.next(wet);
			}
			out[i] = wet * WET;
		}
	}

	/** How long a sound takes to go once around the combs, on average: each turn keeps {@link Shape#feedback}. */
	static double loopSeconds() {
		return LOOP_SECONDS;
	}

	/** Forgets its tail. */
	void clear() {
		Arrays.fill(preDelay, 0f);
		for (Comb comb : combs) {
			Arrays.fill(comb.buffer, 0f);
			comb.store = 0;
		}
		for (Allpass allpass : allpasses) {
			Arrays.fill(allpass.buffer, 0f);
		}
	}

	/** The character of each reverb: how long it rings, how dull its tail, how late it starts. */
	record Shape(float feedback, float damping, double preDelayMs) {
		private static final Shape ROOM = new Shape(0.70f, 0.45f, 5);
		private static final Shape HALL = new Shape(0.84f, 0.30f, 25);
		private static final Shape PLATE = new Shape(0.80f, 0.10f, 0);

		static Shape of(ReverbType type) {
			return switch (type) {
				case ROOM -> ROOM;
				case HALL -> HALL;
				case PLATE -> PLATE;
			};
		}
	}

	/**
	 * {@code value}, or 0 once it is too small to hear: a fading tail would otherwise settle on subnormal floats,
	 * which never reach 0 and which the CPU computes many times slower.
	 */
	private static float flush(float value) {
		return Math.abs(value) < SILENT ? 0f : value;
	}

	/** A feedback comb whose loop is low-passed: the tail darkens as it fades. */
	private static final class Comb {
		private final float[] buffer;
		private int at;
		private float store;

		Comb(int length) {
			buffer = new float[length];
		}

		float next(float x, float feedback, float damping) {
			float y = buffer[at];
			store = flush(y * (1 - damping) + store * damping);
			buffer[at] = flush(x + store * feedback);
			at = (at + 1) % buffer.length;
			return y;
		}
	}

	/** A Schroeder allpass: it smears the echoes without colouring them. */
	private static final class Allpass {
		private final float[] buffer;
		private int at;

		Allpass(int length) {
			buffer = new float[length];
		}

		float next(float x) {
			float delayed = buffer[at];
			buffer[at] = flush(x + delayed * ALLPASS_FEEDBACK);
			at = (at + 1) % buffer.length;
			return delayed - x;
		}
	}
}
