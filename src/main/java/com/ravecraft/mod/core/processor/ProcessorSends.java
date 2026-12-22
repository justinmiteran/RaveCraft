package com.ravecraft.mod.core.processor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Paces what the processor's screen sends: its four outputs share one budget, each change waits its turn, only the
 * latest value of an output goes, and the outputs take turns. It also says when the screen may take the server's value
 * of an output again: once nothing waits for it and its last send had time to come back.
 */
public final class ProcessorSends {
	private static final long NEVER = Long.MIN_VALUE / 2;

	private final int intervalTicks;
	private final int holdTicks;
	private final ProcessorOutput[] waiting = new ProcessorOutput[ProcessorSettings.OUTPUTS];
	private final long[] sentAt = new long[ProcessorSettings.OUTPUTS];
	private long lastSend = NEVER;
	private int lastOutput = ProcessorSettings.OUTPUTS - 1;

	/**
	 * One output sent of a processor.
	 *
	 * @param output the output, from 0
	 * @param value its settings
	 */
	public record Send(int output, ProcessorOutput value) {
	}

	/**
	 * A pacer.
	 *
	 * @param intervalTicks the ticks between two sends, all outputs together
	 * @param holdTicks the ticks after an output's send during which the server's value of it is not taken
	 */
	public ProcessorSends(int intervalTicks, int holdTicks) {
		this.intervalTicks = intervalTicks;
		this.holdTicks = holdTicks;
		Arrays.fill(sentAt, NEVER);
	}

	/**
	 * A new value of an output.
	 *
	 * @param output the output, from 0
	 * @param value its settings
	 * @param tick the current tick
	 * @return what goes now, if the budget allows
	 */
	public Optional<Send> offer(int output, ProcessorOutput value, long tick) {
		waiting[output] = value;
		return tick(tick);
	}

	/**
	 * Called every tick: the next waiting output, in turn, once the interval is over.
	 *
	 * @param tick the current tick
	 * @return what goes now, or empty
	 */
	public Optional<Send> tick(long tick) {
		if (tick - lastSend < intervalTicks) {
			return Optional.empty();
		}
		Optional<Send> next = next();
		next.ifPresent(send -> {
			lastSend = tick;
			sentAt[send.output()] = tick;
		});
		return next;
	}

	/**
	 * Everything waiting, whatever the budget, as when the screen closes.
	 *
	 * @return the sends, in turn
	 */
	public List<Send> flush() {
		List<Send> all = new ArrayList<>();
		for (Optional<Send> next = next(); next.isPresent(); next = next()) {
			all.add(next.get());
		}
		return all;
	}

	/**
	 * The settings the screen shows: the server's for each output that settled, the screen's own for the others.
	 *
	 * @param local what the screen shows
	 * @param server what the block last received
	 * @param tick the current tick
	 * @return the merged settings
	 */
	public ProcessorSettings resync(ProcessorSettings local, ProcessorSettings server, long tick) {
		ProcessorSettings merged = local;
		for (int i = 0; i < ProcessorSettings.OUTPUTS; i++) {
			if (waiting[i] == null && tick - sentAt[i] >= holdTicks) {
				merged = merged.with(i, server.output(i));
			}
		}
		return merged;
	}

	/** The next waiting output after the last one sent, taken off the waiting list. */
	private Optional<Send> next() {
		for (int step = 1; step <= ProcessorSettings.OUTPUTS; step++) {
			int output = (lastOutput + step) % ProcessorSettings.OUTPUTS;
			if (waiting[output] != null) {
				Send send = new Send(output, waiting[output]);
				waiting[output] = null;
				lastOutput = output;
				return Optional.of(send);
			}
		}
		return Optional.empty();
	}
}
