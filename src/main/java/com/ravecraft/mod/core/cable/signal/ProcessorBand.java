package com.ravecraft.mod.core.cable.signal;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.processor.ProcessorOutput;
import com.ravecraft.mod.core.processor.ProcessorSource;
import com.ravecraft.mod.core.speaker.OutputChannel;

/**
 * What the system processors on a signal's way let through to a speaker.
 *
 * @param processor the last processor crossed
 * @param output its output the signal left by, from 0; -1 when no processor was crossed
 * @param lowCutHz what is cut below, or {@link ProcessorOutput#CUT_OFF}
 * @param highCutHz what is cut above, or {@link ProcessorOutput#CUT_OFF}
 * @param limitDb the limiter threshold, in decibels
 * @param limiting whether a limiter is on
 * @param mono whether the output mixes both inputs
 * @param gainDb the gain of the signal at that output, before its limiter: what comes in plus the output's gain, in
 *     decibels; {@link #SILENT_DB} at the lowest
 */
public record ProcessorBand(DevicePos processor, int output, int lowCutHz, int highCutHz, int limitDb, boolean limiting,
		boolean mono, double gainDb) {
	/** The lowest gain kept, so that a fader at the bottom (negative infinity) stays a finite number. */
	public static final double SILENT_DB = -200;
	/** No processor crossed: the full band, no limiter. Its position is a placeholder: read {@code processor()} only when {@code present()}. */
	public static final ProcessorBand NONE = new ProcessorBand(new DevicePos(0, 0, 0), -1, ProcessorOutput.CUT_OFF,
			ProcessorOutput.CUT_OFF, 0, false, false, 0);

	/** Keeps the gain finite. */
	public ProcessorBand {
		gainDb = Math.max(gainDb, SILENT_DB);
	}

	/**
	 * The band of one processor output.
	 *
	 * @param processor the processor
	 * @param output the output, from 0
	 * @param settings what is set on it
	 * @return the band, its gain that of the output alone (see {@link #after})
	 */
	public static ProcessorBand of(DevicePos processor, int output, ProcessorOutput settings) {
		return new ProcessorBand(processor, output, settings.lowCutHz(), settings.highCutHz(),
				settings.limiter().thresholdDb(), settings.limiter().on(), settings.source() == ProcessorSource.BOTH,
				settings.gainDb());
	}

	/**
	 * This band for a signal that comes in with a gain.
	 *
	 * @param inDb the gain of the signal entering the processor, in decibels
	 * @return the band, that gain added to its own
	 */
	public ProcessorBand after(double inDb) {
		return new ProcessorBand(processor, output, lowCutHz, highCutHz, limitDb, limiting, mono, gainDb + inDb);
	}

	/**
	 * How far its limiter keeps the level under the gain: what the amplifiers behind it are spared. The audio carries
	 * the full gain; the client's peak limiter does the cutting.
	 *
	 * @return the decibels over the threshold, 0 when the limiter is off or not reached
	 */
	public double overLimitDb() {
		return limiting ? Math.max(0, gainDb - limitDb) : 0;
	}

	/**
	 * Whether a processor was crossed.
	 *
	 * @return false for {@link #NONE}
	 */
	public boolean present() {
		return output >= 0;
	}

	/**
	 * The channel a speaker behind this band plays.
	 *
	 * @param channel the channel it would play without a processor
	 * @return both channels when the output mixes both inputs, else {@code channel}
	 */
	public OutputChannel channel(OutputChannel channel) {
		// shortcut: an A+B output with only one input cabled still plays both channels, upgrade when outputs track which inputs carry a signal.
		return mono ? OutputChannel.BOTH : channel;
	}

	/**
	 * This band, then another processor after it: the narrowest of both, named after the later one.
	 *
	 * @param next the band of the later processor
	 * @return the highest low cut, the lowest high cut that is not off, the lowest threshold of a limiter that is on,
	 *     mono if either is, the gain at the later output
	 */
	public ProcessorBand then(ProcessorBand next) {
		if (!present() || !next.present()) {
			return present() ? this : next;
		}
		int limit = next.limitDb;
		if (limiting) {
			limit = next.limiting ? Math.min(limitDb, next.limitDb) : limitDb;
		}
		return new ProcessorBand(next.processor, next.output, Math.max(lowCutHz, next.lowCutHz),
				lowestCut(highCutHz, next.highCutHz), limit, limiting || next.limiting, mono || next.mono, next.gainDb);
	}

	/** The lower of two high cuts, an off one cutting nothing. */
	private static int lowestCut(int a, int b) {
		if (a == ProcessorOutput.CUT_OFF || b == ProcessorOutput.CUT_OFF) {
			return Math.max(a, b);
		}
		return Math.min(a, b);
	}
}
