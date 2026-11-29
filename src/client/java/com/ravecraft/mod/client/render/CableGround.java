package com.ravecraft.mod.client.render;

import com.ravecraft.mod.core.cable.CableCurve;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The ground a drawn cable lies on: the top of the collision shape of the block a point sinks into, but for the devices
 * the cable is plugged into, which it leaves instead of climbing over.
 */
final class CableGround {
	private CableGround() {
	}

	/**
	 * The solid blocks of {@code level} but {@code ends}, as a cable's ground.
	 *
	 * @param level where the cable hangs
	 * @param ends the blocks of the devices the cable is plugged into
	 * @return its ground
	 */
	static CableCurve.Ground of(BlockGetter level, BlockPos... ends) {
		Set<BlockPos> plugged = Set.of(ends);
		return (x, y, z) -> {
			BlockPos pos = BlockPos.containing(x, y, z);
			if (plugged.contains(pos)) {
				return Double.NaN;
			}
			VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
			return shape.isEmpty() ? Double.NaN : pos.getY() + shape.max(Direction.Axis.Y);
		};
	}
}
