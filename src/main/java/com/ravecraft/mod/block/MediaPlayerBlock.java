package com.ravecraft.mod.block;

import java.util.Optional;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** The media player: a speaker's queue and screen, without a speaker. Cables carry its sound to the linked speakers. */
public class MediaPlayerBlock extends SpeakerBlock {
	/**
	 * A media player, off and facing north by default.
	 *
	 * @param properties the block's properties
	 */
	public MediaPlayerBlock(BlockBehaviour.Properties properties) {
		super(properties, Optional.empty(), Block.box(0, 0, 1.5, 16, 6, 15));
	}
}
