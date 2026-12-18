package com.ravecraft.mod.core.controls;

import java.util.Optional;

/**
 * Paces what a screen sends to the server: a change goes at once when the last send is old enough, otherwise it waits
 * and only the latest one goes when the interval is over, so the server's rate limit never drops the final value.
 *
 * @param <T> what is sent
 */
public final class SendPacer<T> {
	private final int intervalTicks;
	private long lastSent;
	private boolean sentOnce;
	private T waiting;
	private boolean hasWaiting;

	/**
	 * A pacer that sends at most once per {@code intervalTicks}.
	 *
	 * @param intervalTicks the ticks between two sends
	 */
	public SendPacer(int intervalTicks) {
		this.intervalTicks = intervalTicks;
	}

	/**
	 * A new value to send.
	 *
	 * @param value the value
	 * @param tick the current tick
	 * @return the value, when it goes now; empty when it waits
	 */
	public Optional<T> offer(T value, long tick) {
		waiting = value;
		hasWaiting = true;
		return tick(tick);
	}

	/**
	 * Called every tick: the waiting value, once the interval is over.
	 *
	 * @param tick the current tick
	 * @return the value to send now, or empty
	 */
	public Optional<T> tick(long tick) {
		if (!hasWaiting || sentOnce && tick - lastSent < intervalTicks) {
			return Optional.empty();
		}
		lastSent = tick;
		sentOnce = true;
		return flush();
	}

	/**
	 * The waiting value, sent now whatever the interval, as when the screen closes.
	 *
	 * @return the value to send, or empty when nothing waits
	 */
	public Optional<T> flush() {
		if (!hasWaiting) {
			return Optional.empty();
		}
		hasWaiting = false;
		return Optional.of(waiting);
	}
}
