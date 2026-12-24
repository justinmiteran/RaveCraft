package com.ravecraft.mod.datagen.model;

import static com.ravecraft.mod.datagen.model.ItemModels.handAndIcon;
import static com.ravecraft.mod.datagen.model.ItemModels.powered;
import static com.ravecraft.mod.datagen.model.ItemModels.tinted;
import static com.ravecraft.mod.datagen.model.Models.ON;
import static com.ravecraft.mod.datagen.model.Models.OVERLAY;

import com.ravecraft.mod.block.AudioSourceBlock;
import com.ravecraft.mod.block.SpeakerBlock;
import com.ravecraft.mod.registry.ModBlocks;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * The standalone speakers. Each block model is a hand-written Blockbench export ({@code models/block/<id>.json})
 * whose LED face shows {@code <id>_<face>_on} while on. The fabric is on tint layer 0, in the item's dye colour.
 */
final class SpeakerModels {
	private final Models models;

	SpeakerModels(Models models) {
		this.models = models;
	}

	/** Writes the blockstates, models and item models of the speakers. */
	void generate() {
		speaker(ModBlocks.PORTABLE_SPEAKER, TextureSlot.TOP); // its buttons and LED are on top
		speaker(ModBlocks.PARTY_SPEAKER, TextureSlot.SIDE); // its control panel is on the side
	}

	private void speaker(Block block, TextureSlot ledFace) {
		Identifier off = Models.model(block);
		Identifier on = models.withFaceOn(block, off, ledFace);
		models.facing(block, BlockModelGenerators.createBooleanModelDispatch(AudioSourceBlock.POWERED,
				Models.variant(on), Models.variant(off)));
		Item item = block.asItem();
		int fabric = SpeakerBlock.DEFAULT_COLOR;
		models.item(item, handAndIcon(
				powered(tinted(on, fabric), tinted(off, fabric)),
				powered(tinted(models.layeredIcon(item, ON, "", OVERLAY + ON), fabric),
						tinted(models.layeredIcon(item, "", "", OVERLAY), fabric))));
	}
}
