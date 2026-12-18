package com.ravecraft.mod.core.cable.clip;

import com.ravecraft.mod.core.cable.device.DevicePos;
import java.util.List;

/**
 * What became of a cable that lost clips.
 *
 * @param color the colour of the cable, or {@link Segment#NO_COLOR}
 * @param ends the devices at its ends, whose cables changed
 * @param dropped how many cable items fall at the block
 */
public record ClipLoss(int color, List<DevicePos> ends, int dropped) {
	/** Copies the ends. */
	public ClipLoss {
		ends = List.copyOf(ends);
	}
}
