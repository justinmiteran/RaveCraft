package com.ravecraft.mod.world.speaker;

/** A placed line array module, as a column sees it: its angle step, and the head and aim its block shows. */
public interface PlacedLineModule {
	/**
	 * The module's angle step: its gap with the module above it, or its tilt for the top one.
	 *
	 * @return the step, from 0 to the last of {@code ColumnAngles.STEPS_DEG}
	 */
	int step();

	/**
	 * Changes the module's angle step, brought within the steps, and updates its column.
	 *
	 * @param step the new step
	 */
	void setStep(int step);

	/**
	 * Shows the module's place in its column on its block.
	 *
	 * @param head whether it is the head, the one with the sockets
	 * @param aim which tilted model shows its cumulative angle
	 */
	void show(boolean head, int aim);
}
