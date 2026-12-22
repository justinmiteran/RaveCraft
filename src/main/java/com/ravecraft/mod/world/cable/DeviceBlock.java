package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.device.Device;

/** A block that can stand for a device of the cable graph. */
public interface DeviceBlock {
	/**
	 * Whether this block is the one a device stands for.
	 *
	 * @param device a device of the cable graph
	 * @return true when the block is of the kind of that device
	 */
	boolean isDevice(Device device);
}
