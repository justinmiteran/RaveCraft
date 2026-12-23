package com.ravecraft.mod.block;

import com.ravecraft.mod.core.speaker.StackRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** What the block below a linked speaker offers it, read for {@link StackRules}. */
public final class SpeakerSupport {
	private SpeakerSupport() {
	}

	/**
	 * What the block at {@code pos} offers to a speaker standing on it.
	 *
	 * @param level the level
	 * @param pos the block below the speaker
	 * @return the kind of support
	 */
	public static StackRules.Support at(LevelReader level, BlockPos pos) {
		BlockState below = level.getBlockState(pos);
		if (below.getBlock() instanceof LinkedSpeakerBlock speaker) {
			return StackRules.supportOf(speaker.kind());
		}
		if (below.getBlock() instanceof LineModuleBlock) {
			return StackRules.Support.LINE_MODULE;
		}
		if (below.getBlock() instanceof TrussBlock || isPlate(below)) {
			return StackRules.Support.STAND;
		}
		return Block.canSupportCenter(level, pos, Direction.UP) ? StackRules.Support.GROUND : StackRules.Support.NONE;
	}

	private static boolean isPlate(BlockState state) {
		return state.getBlock() instanceof TripodBlock && TripodBlock.isPlate(state);
	}

	/**
	 * Whether a linked speaker of {@code speaker}'s kind holds at {@code pos}.
	 *
	 * @param speaker the speaker block
	 * @param level the level
	 * @param pos the speaker's position
	 * @return whether the block below accepts it
	 */
	static boolean holds(LinkedSpeakerBlock speaker, LevelReader level, BlockPos pos) {
		return StackRules.accepts(speaker.kind(), at(level, pos.below()));
	}
}
