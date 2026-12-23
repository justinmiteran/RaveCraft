package com.ravecraft.mod.datagen.model;

import static com.ravecraft.mod.datagen.model.ItemModels.handAndIcon;
import static com.ravecraft.mod.datagen.model.ItemModels.plain;
import static com.ravecraft.mod.datagen.model.Models.BARE;

import com.ravecraft.mod.block.LineArrayBlock;
import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.core.speaker.ColumnRules;
import com.ravecraft.mod.registry.LineArrayBlocks;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * The line array: the speaker, the festival sub, the bumper and the chain hoist. The speaker has one model per place in
 * its column, {@code <id>} on the ground and {@code <id>_place_<n>} hanging, each with and without its grille, written
 * by {@code tools/textures/line_array.py}.
 */
final class LineArrayModels {
	private static final String BACK = "_back";

	private final Models models;
	private final LinkedSpeakerModels speakers;

	LineArrayModels(Models models) {
		this.models = models;
		speakers = new LinkedSpeakerModels(models);
	}

	/** Writes the blockstates, models and item models of the line array blocks. */
	void generate() {
		speaker(LineArrayBlocks.SPEAKER);
		speakers.paSpeaker(LineArrayBlocks.FESTIVAL_SUB);
		hanging(LineArrayBlocks.BUMPER);
		hanging(LineArrayBlocks.HOIST);
		// The game's own chain model, so that it follows the player's resource pack.
		models.generators().blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(LineArrayBlocks.HOIST_CHAIN,
				Models.variant(ModelLocationUtils.getModelLocation(Blocks.IRON_CHAIN))));
	}

	private void speaker(Block block) {
		List<FaceModels> covered = places(block, "");
		List<FaceModels> bare = places(block, BARE);
		models.facing(block, PropertyDispatch.initial(LineArrayBlock.PLACE, LinkedSpeakerBlock.GRILLE, LinkedSpeakerBlock.LIT)
				.generate((place, grille, lit) -> Models.variant((grille ? covered : bare).get(place)
						.model(TextureSlot.BACK, lit ? BACK + Models.ON : BACK))));
		speakers.item(block, LinkedSpeakerBlock.DEFAULT_COLOR);
	}

	/** The models of every place, in order. */
	private List<FaceModels> places(Block block, String suffix) {
		return IntStream.rangeClosed(ColumnRules.GROUND, ColumnRules.MAX_BLOCKS)
				.mapToObj(place -> place == ColumnRules.GROUND ? suffix : "_place_" + place + suffix)
				.map(name -> models.faces(block, Models.model(block, name), Map.of(TextureSlot.BACK, BACK)))
				.toList();
	}

	/** The bumper or the hoist: one model turned to its facing, and a flat icon. */
	private void hanging(Block block) {
		models.generators().blockStateOutput.accept(MultiVariantGenerator.dispatch(block, Models.variant(Models.model(block)))
				.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		Item item = block.asItem();
		models.item(item, handAndIcon(plain(Models.model(block)), plain(models.icon(item, ""))));
	}
}
