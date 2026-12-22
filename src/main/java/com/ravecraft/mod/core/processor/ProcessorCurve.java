package com.ravecraft.mod.core.processor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** What the cuts of a processor's outputs do to each frequency, to draw them on its screen. */
public final class ProcessorCurve {
	/** Twice the order of a 24 dB per octave Butterworth filter: its response falls as the 8th power of the ratio. */
	private static final double POWER = 8;
	private static final double DB_PER_DECADE = 10;

	private ProcessorCurve() {
	}

	/**
	 * Outputs drawn as one curve: they let the same band through.
	 *
	 * @param outputs the outputs, from 0
	 * @param lowCutHz their low cut, or {@link ProcessorOutput#CUT_OFF}
	 * @param highCutHz their high cut, or {@link ProcessorOutput#CUT_OFF}
	 */
	public record Group(List<Integer> outputs, int lowCutHz, int highCutHz) {
		/**
		 * Copies the outputs.
		 *
		 * @param outputs the outputs
		 * @param lowCutHz their low cut
		 * @param highCutHz their high cut
		 */
		public Group {
			outputs = List.copyOf(outputs);
		}

		/**
		 * The preset whose band this is, to name the curve.
		 *
		 * @return the preset, or nothing when the band is none of theirs
		 */
		public Optional<ProcessorPreset> preset() {
			ProcessorOutput fresh = ProcessorOutput.fresh(ProcessorSource.A);
			for (ProcessorPreset preset : ProcessorPreset.values()) {
				ProcessorOutput set = fresh.with(preset);
				if (set.lowCutHz() == lowCutHz && set.highCutHz() == highCutHz) {
					return Optional.of(preset);
				}
			}
			return Optional.empty();
		}
	}

	/**
	 * The gain of an output's cuts at a frequency.
	 *
	 * @param output the output
	 * @param hz the frequency, in hertz
	 * @return the gain, in decibels: 0 in the band, 3 dB down at a cut, then 24 dB per octave
	 */
	public static double db(ProcessorOutput output, double hz) {
		double db = 0;
		if (output.lowCutHz() != ProcessorOutput.CUT_OFF) {
			db -= DB_PER_DECADE * Math.log10(1 + Math.pow(output.lowCutHz() / hz, POWER));
		}
		if (output.highCutHz() != ProcessorOutput.CUT_OFF) {
			db -= DB_PER_DECADE * Math.log10(1 + Math.pow(hz / output.highCutHz(), POWER));
		}
		return db;
	}

	/**
	 * The curves of a processor: one per band, its outputs in order; a muted output has none.
	 *
	 * @param settings the processor
	 * @return the curves, in the order of their first output
	 */
	public static List<Group> groups(ProcessorSettings settings) {
		List<Group> groups = new ArrayList<>();
		for (int i = 0; i < ProcessorSettings.OUTPUTS; i++) {
			ProcessorOutput output = settings.output(i);
			if (!output.muted()) {
				add(groups, i, output);
			}
		}
		return List.copyOf(groups);
	}

	private static void add(List<Group> groups, int index, ProcessorOutput output) {
		for (int g = 0; g < groups.size(); g++) {
			Group group = groups.get(g);
			if (group.lowCutHz() == output.lowCutHz() && group.highCutHz() == output.highCutHz()) {
				List<Integer> outputs = new ArrayList<>(group.outputs());
				outputs.add(index);
				groups.set(g, new Group(outputs, group.lowCutHz(), group.highCutHz()));
				return;
			}
		}
		groups.add(new Group(List.of(index), output.lowCutHz(), output.highCutHz()));
	}
}
