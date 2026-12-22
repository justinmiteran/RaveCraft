package com.ravecraft.mod.core.processor;

import java.util.Locale;

/** Which of the processor's inputs an output takes. */
public enum ProcessorSource {
	A, B, BOTH;

	/**
	 * Whether an input feeds this source.
	 *
	 * @param input the input, 0 for A and 1 for B
	 * @return whether it is taken
	 */
	public boolean takes(int input) {
		return this == BOTH || ordinal() == input;
	}

	/**
	 * The name it is saved under.
	 *
	 * @return the name
	 */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}
}
