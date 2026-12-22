package com.ravecraft.mod.core.processor;

import java.util.ArrayList;
import java.util.List;

/**
 * What is set on a system processor.
 *
 * @param outputs exactly {@link #OUTPUTS} outputs
 */
public record ProcessorSettings(List<ProcessorOutput> outputs) {
	/** How many outputs a processor has. */
	public static final int OUTPUTS = 4;
	/** A freshly placed processor: outputs alternate between A and B. */
	public static final ProcessorSettings DEFAULT = new ProcessorSettings(List.of(
			ProcessorOutput.fresh(ProcessorSource.A), ProcessorOutput.fresh(ProcessorSource.B),
			ProcessorOutput.fresh(ProcessorSource.A), ProcessorOutput.fresh(ProcessorSource.B)));

	/** Copies the list and checks its size. */
	public ProcessorSettings {
		outputs = List.copyOf(outputs);
		if (outputs.size() != OUTPUTS) {
			throw new IllegalArgumentException("A processor has " + OUTPUTS + " outputs, not " + outputs.size());
		}
	}

	/**
	 * One output.
	 *
	 * @param index the output, from 0
	 * @return its settings
	 * @throws IllegalArgumentException if there is no such output
	 */
	public ProcessorOutput output(int index) {
		return outputs.get(checked(index));
	}

	/**
	 * These settings with another output.
	 *
	 * @param index the output, from 0
	 * @param output its new settings
	 * @return the new settings
	 * @throws IllegalArgumentException if there is no such output
	 */
	public ProcessorSettings with(int index, ProcessorOutput output) {
		List<ProcessorOutput> changed = new ArrayList<>(outputs);
		changed.set(checked(index), output);
		return new ProcessorSettings(changed);
	}

	private static int checked(int index) {
		if (index < 0 || index >= OUTPUTS) {
			throw new IllegalArgumentException("No output " + index);
		}
		return index;
	}
}
