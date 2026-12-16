package com.ravecraft.mod.datagen.model;

import static com.ravecraft.mod.datagen.model.ItemModels.handAndIcon;
import static com.ravecraft.mod.datagen.model.ItemModels.plain;

import com.ravecraft.mod.block.TripodBlock;
import com.ravecraft.mod.registry.ModBlocks;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** The stands speakers sit on: hand-written models, and a flat icon in the inventory. */
final class StandModels {
	private final Models models;

	StandModels(Models models) {
		this.models = models;
	}

	/** Writes the blockstates, models and item models of the truss and the tripod. */
	void generate() {
		Block truss = ModBlocks.SPEAKER_TRUSS;
		models.generators().blockStateOutput.accept(
				BlockModelGenerators.createSimpleBlock(truss, Models.variant(Models.model(truss))));
		item(truss.asItem(), Models.model(truss));
		Block tripod = ModBlocks.SPEAKER_TRIPOD;
		models.generators().blockStateOutput.accept(MultiVariantGenerator.dispatch(tripod)
				.with(PropertyDispatch.initial(TripodBlock.HEIGHT, TripodBlock.PART)
						.generate((height, part) -> Models.variant(Models.model(tripod, tripodPart(height, part))))));
		item(tripod.asItem(), Models.model(tripod, tripodPart(1, 0)));
	}

	/** The model of a tripod part. A part above the plate never exists; it gets any model. */
	private static String tripodPart(int height, int part) {
		if (part == 0) {
			return height == 1 ? "_base_top" : "_base";
		}
		if (part < height - 1) {
			return "_mid";
		}
		return part == 1 ? "_mid_top" : "_top";
	}

	private void item(Item item, Identifier model) {
		models.item(item, handAndIcon(plain(model), plain(models.icon(item, ""))));
	}
}
