package com.ravecraft.mod.block;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.world.speaker.ColumnAnchor;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** The festival sub: a linked sub that also holds the line array column standing on it. */
public class FestivalSubBlock extends LinkedSpeakerBlock implements ColumnAnchor {
	/**
	 * A full-block festival sub with its grille.
	 *
	 * @param properties the block's properties
	 */
	public FestivalSubBlock(BlockBehaviour.Properties properties) {
		super(properties, SpeakerKind.FESTIVAL_SUB, Block.box(0, 0, 0, 16, 16, 16));
	}

	@Override
	public boolean anchors(Direction modules) {
		return modules == Direction.UP;
	}
}
