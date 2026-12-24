package com.ravecraft.mod.block;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.world.SplitSpeaker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A linked speaker in two halves: only the main one has a block entity and drops the speaker, and it gets every click
 * on the filler.
 */
public abstract class SplitSpeakerBlock extends LinkedSpeakerBlock implements SplitSpeaker {
	/**
	 * A speaker in two halves.
	 *
	 * @param properties the block's properties
	 * @param kind the kind of speaker
	 * @param north the main half's outline facing north
	 * @param defaultColor the colour of its grille while undyed
	 */
	protected SplitSpeakerBlock(BlockBehaviour.Properties properties, SpeakerKind kind, VoxelShape north,
			int defaultColor) {
		super(properties, kind, north, defaultColor);
	}

	/** Only the main half drops the speaker: a player who breaks the filler in creative removes the main half first. */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		BlockPos main = SplitSpeaker.base(level, pos);
		if (!level.isClientSide() && player.preventsBlockDrops() && !main.equals(pos)) {
			level.setBlock(main, level.getFluidState(main).createLegacyBlock(),
					Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	/** A click on the filler reaches the main half. */
	@Override
	protected BlockPos speakerPos(LevelReader level, BlockPos pos) {
		return SplitSpeaker.base(level, pos);
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return isFiller(state) ? null : super.newBlockEntity(pos, state);
	}
}
