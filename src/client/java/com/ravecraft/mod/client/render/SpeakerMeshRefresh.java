package com.ravecraft.mod.client.render;

import com.ravecraft.mod.blockentity.LinkedSpeakerBlockEntity;
import com.ravecraft.mod.core.world.Countdown;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Draws the blocks around a linked speaker again a moment after it appears. A tripod moves its speaker with several
 * block changes at once, and the game rebuilds the section's image for each; now and then an older rebuild lands last
 * and leaves the speaker drawn where it was. One more rebuild, once the changes have settled, puts it right.
 */
public final class SpeakerMeshRefresh {
	/** How long after a speaker appears its blocks are drawn again, in ticks. */
	private static final int DELAY_TICKS = 10;
	private final Countdown<BlockPos> waiting = new Countdown<>();

	/**
	 * Watches a block entity that appeared: a linked speaker gets its blocks drawn again once the delay is over.
	 *
	 * @param blockEntity the block entity
	 */
	public void loaded(BlockEntity blockEntity) {
		if (blockEntity instanceof LinkedSpeakerBlockEntity) {
			waiting.start(blockEntity.getBlockPos().immutable(), DELAY_TICKS);
		}
	}

	/**
	 * Draws again the blocks of the speakers whose delay is over.
	 *
	 * @param level the client level, or null
	 */
	public void tick(@Nullable ClientLevel level) {
		for (BlockPos pos : waiting.tick()) {
			if (level != null) {
				BlockState state = level.getBlockState(pos);
				level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
			}
		}
	}
}
