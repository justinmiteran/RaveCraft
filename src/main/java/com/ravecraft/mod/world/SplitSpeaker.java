package com.ravecraft.mod.world;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

/** A speaker block in two halves: the main one is the speaker, the filler only fills space. */
public interface SplitSpeaker {
	/**
	 * Whether {@code state}, one of this block's, is the filler half.
	 *
	 * @param state a state of this block
	 * @return true for the filler
	 */
	boolean isFiller(BlockState state);

	/**
	 * Where the main half of a filler stands, whether it is there or not.
	 *
	 * @param filler the filler's state
	 * @param pos the filler's position
	 * @return the main half's position
	 */
	BlockPos mainPos(BlockState filler, BlockPos pos);

	/**
	 * The cells a placement fills.
	 *
	 * @param context the placement
	 * @return the main half's cell, then the filler's
	 */
	List<BlockPos> cells(BlockPlaceContext context);

	/**
	 * Whether {@code state} is the filler half of any split speaker.
	 *
	 * @param state a block state
	 * @return true for a filler
	 */
	static boolean filler(BlockState state) {
		return state.getBlock() instanceof SplitSpeaker split && split.isFiller(state);
	}

	/**
	 * Where the main half of the block at {@code pos} stands: {@code pos} itself, unless it is a filler whose main half
	 * is there.
	 *
	 * @param level the level
	 * @param pos the block's position
	 * @return the main half's position
	 */
	static BlockPos base(LevelReader level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof SplitSpeaker split) || !split.isFiller(state)) {
			return pos;
		}
		BlockPos main = split.mainPos(state, pos);
		BlockState mainState = level.getBlockState(main);
		return mainState.is(state.getBlock()) && !split.isFiller(mainState) ? main : pos;
	}
}
