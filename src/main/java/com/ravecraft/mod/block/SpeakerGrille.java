package com.ravecraft.mod.block;

import com.ravecraft.mod.blockentity.LinkedSpeakerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Takes the grille off a linked speaker and puts one back on. The colour goes with the grille, except on a rave speaker,
 * whose inside keeps it.
 */
final class SpeakerGrille {
	private SpeakerGrille() {
	}

	/**
	 * A sneak-click with an empty hand takes the grille off and gives it, dyed as it was, to the player; in creative,
	 * only when the player has none like it.
	 */
	static InteractionResult takeOff(BlockState state, Level level, BlockPos pos, Player player) {
		if (!player.getMainHandItem().isEmpty() || !state.getValue(LinkedSpeakerBlock.GRILLE)) {
			return InteractionResult.PASS;
		}
		if (level.getBlockEntity(pos) instanceof LinkedSpeakerBlockEntity speaker && !level.isClientSide()) {
			ItemStack grille = speaker.grille();
			if (!speaker.kind().isRave()) {
				speaker.setDyedColor(null);
			}
			level.setBlock(pos, state.setValue(LinkedSpeakerBlock.GRILLE, false), Block.UPDATE_ALL);
			if (!player.hasInfiniteMaterials() || !player.getInventory().contains(grille)) {
				player.getInventory().placeItemBackInInventory(grille, Prediction.SERVER_ONLY);
			}
		}
		return InteractionResult.SUCCESS;
	}

	/**
	 * A grille in hand goes back on a speaker that has none, with the grille's colour; an undyed one leaves a rave
	 * speaker's colour.
	 */
	static InteractionResult putOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
		if (level.getBlockEntity(pos) instanceof LinkedSpeakerBlockEntity speaker && !level.isClientSide()) {
			DyedItemColor color = stack.get(DataComponents.DYED_COLOR);
			level.setBlock(pos, state.setValue(LinkedSpeakerBlock.GRILLE, true), Block.UPDATE_ALL);
			if (color != null || !speaker.kind().isRave()) {
				speaker.setDyedColor(color);
			}
			stack.consume(1, player);
		}
		return InteractionResult.SUCCESS;
	}
}
