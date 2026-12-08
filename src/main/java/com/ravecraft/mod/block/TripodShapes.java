package com.ravecraft.mod.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The outline of each part of a tripod: legs at the base, a pole, and the plate on top. */
final class TripodShapes {
	/** Nothing stands on a tripod, except a top, which asks for the plate. */
	static final VoxelShape NO_SUPPORT = Shapes.empty();
	private static final VoxelShape LEGS = Block.box(3, 0, 3, 13, 5, 13);
	private static final VoxelShape POLE = Block.box(6, 0, 6, 10, 16, 10);
	private static final VoxelShape PLATE = Shapes.or(Block.box(6, 0, 6, 10, 15, 10), Block.box(4, 15, 4, 12, 16, 12));

	private TripodShapes() {
	}

	/** The outline of the part {@code state} is. */
	static VoxelShape of(BlockState state) {
		VoxelShape pole = TripodBlock.isPlate(state) ? PLATE : POLE;
		return state.getValue(TripodBlock.PART) == 0 ? Shapes.or(pole, LEGS) : pole;
	}
}
