package com.ravecraft.mod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block that hangs from the one above and carries the one below: a chain hoist, its chain or a bumper. When what it
 * hangs from goes, it falls too, and takes with it all that hangs below.
 */
abstract class HangingSupport extends Block {
	HangingSupport(BlockBehaviour.Properties properties) {
		super(properties);
	}

	/** Whether the block above {@code pos} can carry a column: a sturdy bottom face, or a truss. */
	static boolean ceiling(LevelReader level, BlockPos pos) {
		BlockPos above = pos.above();
		BlockState state = level.getBlockState(above);
		return state.getBlock() instanceof TrussBlock || state.isFaceSturdy(level, above, Direction.DOWN);
	}

	/** Whether the block above {@code pos} is a chain hoist or its chain. */
	static boolean hoist(LevelReader level, BlockPos pos) {
		Block above = level.getBlockState(pos.above()).getBlock();
		return above instanceof ChainHoistBlock || above instanceof HoistChainBlock;
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		if (directionToNeighbour == Direction.UP && !state.canSurvive(level, pos)) {
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
	}
}
