package com.ravecraft.mod.datagen.model;

import static com.ravecraft.mod.datagen.model.ItemModels.handAndIcon;
import static com.ravecraft.mod.datagen.model.ItemModels.plain;

import com.ravecraft.mod.block.MixerBlock;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * The mixers' blockstates: a plain block or the Master one, turned with the block. Both models are written by
 * {@code tools/textures/mixers.py} and {@code digital_mixer.py}.
 */
final class MixerModels {
	private final Models models;

	MixerModels(Models models) {
		this.models = models;
	}

	/**
	 * Writes the blockstate and the item model of {@code block}.
	 *
	 * @param block a mixer
	 */
	void mixer(Block block) {
		Identifier master = Models.model(block, "_master");
		models.generators().blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
				.with(BlockModelGenerators.createBooleanModelDispatch(MixerBlock.MASTER,
						Models.variant(master), Models.variant(Models.model(block))))
				.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		Item item = block.asItem();
		models.item(item, handAndIcon(plain(master), plain(models.icon(item, ""))));
	}
}
