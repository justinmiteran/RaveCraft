package com.ravecraft.mod.datagen;

import com.ravecraft.mod.block.MixerBlock;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

/**
 * The mixers' blockstates: a plain block or the Master one, turned with the block. Both models are written by
 * {@code tools/textures/mixers.py}.
 */
final class MixerModels {
	private MixerModels() {
	}

	/**
	 * Writes the blockstate and the item model of {@code block}.
	 *
	 * @param block a mixer
	 * @param generators where the models go
	 */
	static void mixer(Block block, BlockModelGenerators generators) {
		Identifier plain = ModelLocationUtils.getModelLocation(block);
		Identifier master = ModelLocationUtils.getModelLocation(block, "_master");
		generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
				.with(BlockModelGenerators.createBooleanModelDispatch(MixerBlock.MASTER,
						BlockModelGenerators.plainVariant(master), BlockModelGenerators.plainVariant(plain)))
				.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		generators.itemModelOutput.accept(block.asItem(), ItemModelUtils.plainModel(master));
	}
}
