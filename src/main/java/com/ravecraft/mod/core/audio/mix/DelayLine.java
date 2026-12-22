package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.mixer.EffectSettings;
import java.util.Arrays;

/**
 * A delay, one side of it: the first echo comes back whole, each next one keeps a share of the last. A new time glides
 * over a block from the old echo to the new one, so it never clicks. Its buffer is made once. Not thread-safe.
 */
final class DelayLine {
	/** Below this a sample is silence, far under 16-bit resolution (3e-5). */
	private static final float SILENT = 1e-20f;
	private static final double MS = 1_000;
	private static final double PERCENT = 100;

	private final float[] buffer;
	private final double sampleRate;
	private int at;
	/** The time of the last block, in samples; 0 before the first one. */
	private int last;
	private double kept;

	/**
	 * A delay at rest.
	 *
	 * @param sampleRate the sample rate, in hertz
	 */
	DelayLine(double sampleRate) {
		this.sampleRate = sampleRate;
		this.buffer = new float[samples(EffectSettings.MAX_TIME) + 1];
	}

	/**
	 * Runs a block through the delay.
	 *
	 * @param in the dry signal, read only
	 * @param out where the echoes are written
	 * @param count how many samples
	 * @param timeMs the time between two echoes, in milliseconds
	 * @param repeats how much each echo keeps of the last one, in percent
	 */
	void process(float[] in, float[] out, int count, int timeMs, int repeats) {
		int time = samples(timeMs);
		double share = repeats / PERCENT;
		if (last == 0) {
			last = time;
			kept = share;
		}
		for (int i = 0; i < count; i++) {
			double there = (i + 1.0) / count;
			float echo = back(time);
			if (time != last) {
				echo = (float) (echo * there + back(last) * (1 - there));
			}
			out[i] = echo;
			float next = (float) (in[i] + echo * (kept + (share - kept) * there));
			// A fading tail would otherwise settle on subnormal floats, many times slower to compute.
			buffer[at] = Math.abs(next) < SILENT ? 0f : next;
			at = (at + 1) % buffer.length;
		}
		last = time;
		kept = share;
	}

	/** Forgets every echo. */
	void clear() {
		Arrays.fill(buffer, 0f);
		last = 0;
	}

	private float back(int samples) {
		return buffer[Math.floorMod(at - samples, buffer.length)];
	}

	private int samples(int timeMs) {
		return (int) Math.round(timeMs * sampleRate / MS);
	}
}
