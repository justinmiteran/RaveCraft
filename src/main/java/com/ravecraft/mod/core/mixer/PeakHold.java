package com.ravecraft.mod.core.mixer;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * One meter's peak amplitude: raised by the audio thread, let fall by whoever shows it, without losing either's
 * write when they meet. The sum of one block's paths is gathered by the audio thread alone before it is committed.
 */
public final class PeakHold {
	/** The peak, as float bits, so that a raise and a fall never overwrite each other. */
	private final AtomicInteger peak = new AtomicInteger(Float.floatToIntBits(0f));
	/** Audio thread only: the sum of the paths of one block ending here, before {@link #commit()}. */
	private float pending;

	/**
	 * The peak now.
	 *
	 * @return the peak amplitude, 1 at full scale
	 */
	public float peak() {
		return Float.intBitsToFloat(peak.get());
	}

	/**
	 * Raises the peak to {@code value} if it is louder.
	 *
	 * @param value the amplitude
	 */
	public void raise(float value) {
		peak.accumulateAndGet(Float.floatToIntBits(value),
				(now, raised) -> Float.intBitsToFloat(raised) > Float.intBitsToFloat(now) ? raised : now);
	}

	/**
	 * Lets the peak fall, once per tick while it is shown.
	 *
	 * @param decay what the peak is multiplied by
	 */
	public void fall(float decay) {
		peak.accumulateAndGet(Float.floatToIntBits(decay),
				(now, by) -> Float.floatToIntBits(Float.intBitsToFloat(now) * Float.intBitsToFloat(by)));
	}

	/**
	 * Audio thread: adds a path's peak to the sum of this block.
	 *
	 * @param value the path's peak
	 */
	public void add(float value) {
		pending += value;
	}

	/** Audio thread: raises the peak to this block's sum, and starts the next. */
	public void commit() {
		raise(pending);
		pending = 0;
	}
}
