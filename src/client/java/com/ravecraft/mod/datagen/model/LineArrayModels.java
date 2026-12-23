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
 * The line array: the speaker, the festival sub and the bumper.
 */
// shortcut: temporary model, final art in Task 5
final class LineArrayModels {
	private final Models models;

	LineArrayModels(Models models) {
		this.models = models;
	}

	/** Writes the blockstates and item models of the line array blocks. */
	void generate() {
		borrowed(LineArrayBlocks.SPEAKER, ModBlocks.MOLDED_TOP);
		borrowed(LineArrayBlocks.FESTIVAL_SUB, ModBlocks.MOLDED_SUB);
		Block bumper = LineArrayBlocks.BUMPER;
		models.generators().blockStateOutput.accept(MultiVariantGenerator.dispatch(bumper,
				Models.variant(Models.model(ModBlocks.MOLDED_TOP))).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		models.item(bumper.asItem(), plain(Models.model(ModBlocks.MOLDED_TOP)));
	}

	/** The models of {@code source}, with and without grille, for the linked speaker {@code block} and its item. */
	private void borrowed(Block block, Block source) {
		MultiVariant covered = Models.variant(Models.model(source));
		MultiVariant bare = Models.variant(Models.model(source, BARE));
		models.facing(block, PropertyDispatch.initial(LinkedSpeakerBlock.GRILLE).generate(grille -> grille ? covered : bare));
		models.item(block.asItem(), tinted(Models.model(source), LinkedSpeakerBlock.DEFAULT_COLOR));
	}
}
