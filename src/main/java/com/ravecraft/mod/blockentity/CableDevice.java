package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.core.cable.Device;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.Facing4;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** A block entity cables plug into. */
public interface CableDevice {
	/**
	 * The cables plugged into this device.
	 *
	 * @return the cables, at most one per socket
	 */
	List<CableView> cables();

	/**
	 * This device as the cable graph knows it.
	 *
	 * @return the device, empty when no cable plugs into this block
	 */
	Optional<Device> device();

	/**
	 * A horizontal direction, as the core names it.
	 *
	 * @param direction the direction
	 * @return the same direction; north for a vertical one
	 */
	static Facing4 facing(Direction direction) {
		return switch (direction) {
			case EAST -> Facing4.EAST;
			case SOUTH -> Facing4.SOUTH;
			case WEST -> Facing4.WEST;
			default -> Facing4.NORTH;
		};
	}

	/**
	 * A block position, as the core names it.
	 *
	 * @param pos the position
	 * @return the same position
	 */
	static DevicePos pos(BlockPos pos) {
		return new DevicePos(pos.getX(), pos.getY(), pos.getZ());
	}
}
