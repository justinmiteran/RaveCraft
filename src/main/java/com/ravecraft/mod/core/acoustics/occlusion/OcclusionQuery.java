package com.ravecraft.mod.core.acoustics.occlusion;

import org.jspecify.annotations.Nullable;

/**
 * One occlusion asked for: the ends, how loss grows with distance, and what to sum and record.
 *
 * @param listener the listener's position
 * @param source the source's position
 * @param rolloff the distance law's exponent
 * @param maxPathLength the longest detour, in blocks
 * @param maxDetours how many detours are summed with the direct path
 * @param capture records the paths, or null
 */
record OcclusionQuery(double[] listener, double[] source, double rolloff, double maxPathLength, int maxDetours,
		@Nullable PathCapture capture) {
}
