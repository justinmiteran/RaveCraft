package com.ravecraft.mod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** A speaker block two blocks tall, built like a door: its lower half is the speaker, the upper one only fills space. */
public interface TallSpeaker {
	/** Which half a block is. */
	EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

	/**
	 * Where the lower half of the block at {@code pos} stands: below an upper half standing on its lower half, else
	 * {@code pos} itself.
	 *
	 * @param level the level
	 * @param pos the block's position
	 * @return the lower half's position
	 */
	static BlockPos base(LevelReader level, BlockPos pos) {
		BlockState below = level.getBlockState(pos.below());
		boolean paired = isUpper(level.getBlockState(pos)) && below.getBlock() instanceof TallSpeaker
				&& below.getValue(HALF) == DoubleBlockHalf.LOWER;
		return paired ? pos.below() : pos;
	}

	/**
	 * Whether {@code state} is the upper half of a tower.
	 *
	 * @param state a block state
	 * @return true for an upper half
	 */
	static boolean isUpper(BlockState state) {
		return state.getBlock() instanceof TallSpeaker && state.getValue(HALF) == DoubleBlockHalf.UPPER;
	}
}
