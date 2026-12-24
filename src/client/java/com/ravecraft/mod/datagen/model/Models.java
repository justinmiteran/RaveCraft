package com.ravecraft.mod.datagen.model;

import java.util.Map;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * The tools every model family shares, bound to the generators they write to: model names, blockstates that turn
 * with the block, retextured models, icons and item models.
 */
final class Models {
	/** The suffix of a lit model or texture. */
	static final String ON = "_on";
	/** The suffix of a speaker's model or icon without its grille. */
	static final String BARE = "_bare";
	/** The suffix of an icon's untinted top layer. */
	static final String OVERLAY = "_overlay";

	private final BlockModelGenerators generators;

	/**
	 * Tools writing to {@code generators}.
	 *
	 * @param generators where the models go
	 */
	Models(BlockModelGenerators generators) {
		this.generators = generators;
	}

	/** The generators themselves, for vanilla helpers. */
	BlockModelGenerators generators() {
		return generators;
	}

	/** The block's own model, {@code block/<id>}. */
	static Identifier model(Block block) {
		return ModelLocationUtils.getModelLocation(block);
	}

	/** The block's model {@code block/<id><suffix>}. */
	static Identifier model(Block block, String suffix) {
		return ModelLocationUtils.getModelLocation(block, suffix);
	}

	/** A blockstate variant showing {@code model} as it is. */
	static MultiVariant variant(Identifier model) {
		return BlockModelGenerators.plainVariant(model);
	}

	/** Writes the blockstate of {@code block}: {@code models}, turned to the block's horizontal facing. */
	void facing(Block block, PropertyDispatch<MultiVariant> models) {
		generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
				.with(models)
				.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
	}

	/** The models derived from {@code base} by retexturing faces; see {@link FaceModels}. */
	FaceModels faces(Block block, Identifier base, Map<TextureSlot, String> baseTextures) {
		return new FaceModels(block, base, baseTextures, generators);
	}

	/** {@code base} with its {@code face} textured {@code <block>_<face>_on} instead of {@code <block>_<face>}. */
	Identifier withFaceOn(Block block, Identifier base, TextureSlot face) {
		String texture = "_" + face.getId();
		return faces(block, base, Map.of(face, texture)).model(face, texture + ON);
	}

	/** A flat icon of one layer, {@code item/<id><suffix>}. */
	Identifier icon(Item item, String suffix) {
		return ItemModels.icon(item, suffix, generators.modelOutput);
	}

	/** A flat icon of two layers, {@code <item><base>} under {@code <item><overlay>}, saved as {@code <item><suffix>}. */
	Identifier layeredIcon(Item item, String suffix, String base, String overlay) {
		return ItemModels.layeredIcon(item, suffix, base, overlay, generators.modelOutput);
	}

	/** Writes the item model of {@code item}. */
	void item(Item item, ItemModel.Unbaked model) {
		generators.itemModelOutput.accept(item, model);
	}
}
