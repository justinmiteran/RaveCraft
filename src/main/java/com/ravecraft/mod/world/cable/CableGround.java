package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.shape.CableCurve;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.AABB;

/**
 * The ground a drawn cable lies on: the top of the box of a block's collision shape that a point sinks into, so that a
 * cable passes beside a block narrower than its cube, such as a speaker head, instead of climbing over it. The
 * server asks it too, to aim the tail of a loose end where the client draws it.
 */
public final class CableGround {
	private CableGround() {
	}

	/**
	 * The solid blocks of {@code level}, as a cable's ground.
	 *
	 * @param level where the cable hangs
	 * @return its ground
	 */
	public static CableCurve.Ground of(BlockGetter level) {
		return (x, y, z) -> {
			BlockPos pos = BlockPos.containing(x, y, z);
			double inX = x - pos.getX();
			double inY = y - pos.getY();
			double inZ = z - pos.getZ();
			for (AABB box : level.getBlockState(pos).getCollisionShape(level, pos).toAabbs()) {
				if (box.contains(inX, inY, inZ)) {
					return pos.getY() + box.maxY;
				}
			}
			return Double.NaN;
		};
	}
}
