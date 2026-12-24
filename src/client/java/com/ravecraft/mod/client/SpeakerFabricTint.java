package com.ravecraft.mod.client;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.block.SpeakerBlock;
import com.ravecraft.mod.blockentity.FabricTinted;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;

/** Tint layer 0 of a speaker: the portable's fabric, a speaker's grille or a bare rave speaker's inside, in the stored dye. */
public final class SpeakerFabricTint implements BlockTintSource {
	@Override
	public int color(BlockState state) {
		return ARGB.opaque(state.getBlock() instanceof LinkedSpeakerBlock speaker
				? speaker.defaultColor(state) : SpeakerBlock.DEFAULT_COLOR);
	}

	@Override
	public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof FabricTinted speaker
				? ARGB.opaque(speaker.fabricColor())
				: color(state);
	}
}
