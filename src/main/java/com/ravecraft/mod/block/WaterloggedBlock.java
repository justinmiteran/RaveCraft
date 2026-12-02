package com.ravecraft.mod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;

/** A block without a block entity that can sit in water, like a lantern. */
public abstract class WaterloggedBlock extends Block implements SimpleWaterloggedBlock {
	public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

	/**
	 * A block that can sit in water.
	 *
	 * @param properties the block's properties
	 */
	protected WaterloggedBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	/**
	 * The default state, waterlogged when placed in water.
	 *
	 * @param context the placement
	 * @return the placed state, before the block's own properties
	 */
	protected BlockState placed(BlockPlaceContext context) {
		return defaultBlockState().setValue(WATERLOGGED, Waterlogging.inWater(context));
	}

	/**
	 * Lets the water around the block flow when a neighbour changed, if it is waterlogged.
	 *
	 * @param state the block's state
	 * @param level the level
	 * @param ticks the scheduled ticks
	 * @param pos the block's position
	 */
	protected void flow(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos) {
		Waterlogging.flow(state, level, ticks, pos);
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return Waterlogging.fluid(state, super.getFluidState(state));
	}
}
