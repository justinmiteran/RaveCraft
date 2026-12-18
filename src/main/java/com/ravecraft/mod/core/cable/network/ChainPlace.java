package com.ravecraft.mod.core.cable.network;

/**
 * Where a speaker, or the cable that feeds it, sits behind a media player: which output, and how far down its chain.
 *
 * @param output 1 or 2 for the media player's outputs, {@link #NO_OUTPUT} when not behind one
 * @param step 1 for the first speaker of the output, 2 for the next…; 0 with no output
 */
public record ChainPlace(int output, int step) {
	/** The output of a place that is behind no media player. */
	public static final int NO_OUTPUT = 0;
	/** The place of a device or cable behind no media player, or of the media player itself. */
	public static final ChainPlace NONE = new ChainPlace(NO_OUTPUT, 0);

	/**
	 * Whether this place is on the way from the media player to {@code target}.
	 *
	 * @param target a place further down, perhaps
	 * @return true when both are on the same output and this one comes first or is the target
	 */
	public boolean leadsTo(ChainPlace target) {
		return output != NO_OUTPUT && output == target.output && step <= target.step;
	}
}
