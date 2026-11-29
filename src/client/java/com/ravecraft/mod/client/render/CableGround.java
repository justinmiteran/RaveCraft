package com.ravecraft.mod.client.render;

import com.ravecraft.mod.core.cable.CableCurve;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The ground a drawn cable lies on: the top of the collision shape of the block a point sinks into. */
final class CableGround {
	private CableGround() {
	}

	/**
	 * The solid blocks of {@code level}, as a cable's ground.
	 *
	 * @param level where the cable hangs
	 * @return its ground
	 */
	static CableCurve.Ground of(BlockGetter level) {
		return (x, y, z) -> {
			BlockPos pos = BlockPos.containing(x, y, z);
			VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
			return shape.isEmpty() ? Double.NaN : pos.getY() + shape.max(Direction.Axis.Y);
		};
	}
}
