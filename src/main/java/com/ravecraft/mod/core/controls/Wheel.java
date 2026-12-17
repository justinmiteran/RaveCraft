package com.ravecraft.mod.core.controls;

/** What a notch of the mouse wheel does to a slider: one step, up to raise it. */
public final class Wheel {
	private Wheel() {
	}

	/**
	 * The step a wheel movement makes.
	 *
	 * @param scrollY the vertical scroll, positive upward
	 * @return 1 up, -1 down, 0 without vertical scroll
	 */
	public static int step(double scrollY) {
		return (int) Math.signum(scrollY);
	}
}
