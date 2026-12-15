package com.ravecraft.mod.core.mixer;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * One meter's peak amplitude: raised by the audio thread, let fall by whoever shows it, without losing either's
 * write when they meet.
 */
public final class PeakHold {
	/** The peak, as float bits, so that a raise and a fall never overwrite each other. */
	private final AtomicInteger peak = new AtomicInteger(Float.floatToIntBits(0f));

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
}
