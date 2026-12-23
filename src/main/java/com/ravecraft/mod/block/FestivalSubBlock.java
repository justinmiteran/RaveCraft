package com.ravecraft.mod.block;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** The festival sub: a linked sub that also takes line array speakers standing on it. */
public class FestivalSubBlock extends LinkedSpeakerBlock {
	/**
	 * A full-block festival sub with its grille.
	 *
	 * @param properties the block's properties
	 */
	public FestivalSubBlock(BlockBehaviour.Properties properties) {
		super(properties, SpeakerKind.FESTIVAL_SUB, Block.box(0, 0, 0, 16, 16, 16));
	}
}
