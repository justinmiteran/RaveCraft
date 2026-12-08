package com.ravecraft.mod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/** The water a {@code SimpleWaterloggedBlock} of the mod holds, read from its waterlogged property. */
final class Waterlogging {
	private Waterlogging() {
	}

	/** Whether the block is placed in water. */
	static boolean inWater(BlockPlaceContext context) {
		return context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER);
	}

	/** Lets the water around a waterlogged block flow, as vanilla does when a neighbour changes. */
	static void flow(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos) {
		if (state.getValue(BlockStateProperties.WATERLOGGED)) {
			ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		}
	}

	/** Still water when the block is waterlogged, {@code dry} otherwise. */
	static FluidState fluid(BlockState state, FluidState dry) {
		return state.getValue(BlockStateProperties.WATERLOGGED) ? Fluids.WATER.getSource(false) : dry;
	}
}
