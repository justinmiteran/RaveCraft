package com.ravecraft.mod.datagen.model;

import com.ravecraft.mod.client.render.CableMesh;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.registry.MixerBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModItems;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.datagen.v1.provider.FabricModelProvider;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TexturedModel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Blockstates, block models, item models and {@code assets/<modid>/items/*.json}, one family of blocks per class.
 * Custom geometry: design it in Blockbench ({@code art/models}) or {@code tools/textures}, write the JSON to
 * {@code assets/<modid>/models/block/} and reference it from its family. Textures are named flat here and moved to
 * their family folder on output ({@link Textures}).
 */
public class RaveCraftModelProvider extends FabricModelProvider {
	/** Colour of an undyed grille item, lighter than on a speaker so that its holes show. */
	private static final int GRILLE_ITEM_COLOR = 0x79797C;

	private final Textures textures;

	/**
	 * A provider writing to {@code output}.
	 *
	 * @param output the pack the files go to
	 */
	public RaveCraftModelProvider(FabricPackOutput output) {
		super(output);
		textures = Textures.of(output);
	}

	@Override
	public void generateBlockStateModels(BlockModelGenerators flat) {
		BlockModelGenerators generators = new BlockModelGenerators(flat.blockStateOutput, flat.itemModelOutput,
				textures.relocating(flat.modelOutput));
		Models models = new Models(generators);
		new SpeakerModels(models).generate();
		new LinkedSpeakerModels(models).generate();
		new MediaPlayerModels(models).generate();
		AmpModels amps = new AmpModels(models);
		amps.amplifier(AmpBlocks.COMPACT);
		amps.amplifier(AmpBlocks.TOURING);
		amps.processor(AmpBlocks.SYSTEM_PROCESSOR);
		// shortcut: the splitter and the festival amp wear the compact and touring amps' quiet body and back, their LEDs
		// not drawn, until their own textures (Task 8).
		amps.standIn(AmpBlocks.LINE_SPLITTER, AmpBlocks.COMPACT);
		amps.standIn(AmpBlocks.FESTIVAL, AmpBlocks.TOURING);
		MixerBlocks.all().forEach(new MixerModels(models)::mixer);
		new StandModels(models).generate();
		StoneModels.generate(generators);
		for (Block machine : ModBlocks.machines()) {
			generators.createFurnace(machine, TexturedModel.ORIENTABLE_ONLY_TOP);
		}
		ModBlocks.storageBlocks().forEach(generators::createTrivialCube);
	}

	@Override
	public void generateItemModels(ItemModelGenerators flat) {
		ItemModelGenerators generators = new ItemModelGenerators(flat.itemModelOutput,
				textures.relocating(flat.modelOutput));
		Stream.of(ModItems.materials(), ModItems.components(), List.of(ModItems.BLANK_MOLD, ModItems.NETWORK_TESTER),
				ModItems.molds()).flatMap(List::stream)
				.forEach(item -> generators.generateFlatItem(item, ModelTemplates.FLAT_ITEM));
		dyed(generators, ModItems.SPEAKER_GRILLE, GRILLE_ITEM_COLOR);
		dyed(generators, ModItems.AUDIO_CABLE, CableMesh.UNDYED);
	}

	/** An item of two layers, whose first one takes the dye, or {@code undyed}. */
	private static void dyed(ItemModelGenerators generators, Item item, int undyed) {
		Identifier icon = ItemModels.layeredIcon(item, "", Models.OVERLAY, generators.modelOutput);
		generators.itemModelOutput.accept(item, ItemModels.tinted(icon, undyed));
	}
}
