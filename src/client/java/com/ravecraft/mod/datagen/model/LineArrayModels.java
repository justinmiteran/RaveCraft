package com.ravecraft.mod.datagen.model;

import static com.ravecraft.mod.datagen.model.ItemModels.plain;
import static com.ravecraft.mod.datagen.model.ItemModels.tinted;
import static com.ravecraft.mod.datagen.model.Models.BARE;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.world.level.block.Block;

/**
 * The line array: the festival sub, the module and the bumper.
 * shortcut: temporary models borrowed from the molded top and sub, final art in Task 8.
 */
final class LineArrayModels {
	private final Models models;

	LineArrayModels(Models models) {
		this.models = models;
	}

	/** Writes the blockstates and item models of the line array blocks. */
	void generate() {
		MultiVariant sub = Models.variant(Models.model(ModBlocks.MOLDED_SUB));
		MultiVariant bareSub = Models.variant(Models.model(ModBlocks.MOLDED_SUB, BARE));
		models.facing(LineArrayBlocks.FESTIVAL_SUB, PropertyDispatch.initial(LinkedSpeakerBlock.GRILLE)
				.generate(grille -> grille ? sub : bareSub));
		models.item(LineArrayBlocks.FESTIVAL_SUB.asItem(),
				tinted(Models.model(ModBlocks.MOLDED_SUB), LinkedSpeakerBlock.DEFAULT_COLOR));
		LineArrayBlocks.all().forEach(this::borrowedTop);
	}

	/** The molded top's model, turned to the block's facing, for the block and its item. */
	private void borrowedTop(Block block) {
		models.generators().blockStateOutput.accept(MultiVariantGenerator.dispatch(block,
				Models.variant(Models.model(ModBlocks.MOLDED_TOP))).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		models.item(block.asItem(), plain(Models.model(ModBlocks.MOLDED_TOP)));
	}
}
