package com.ravecraft.mod.datagen;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.block.MediaPlayerBlock;
import com.ravecraft.mod.block.TowerSpeakerBlock;
import com.ravecraft.mod.block.SpeakerBlock;
import com.ravecraft.mod.block.TripodBlock;
import com.ravecraft.mod.client.item.property.HasGrille;
import com.ravecraft.mod.client.item.property.SpeakerPowered;
import com.ravecraft.mod.client.render.CableMesh;
import com.ravecraft.mod.registry.HomeSpeakerBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModItems;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.datagen.v1.provider.FabricModelProvider;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.color.item.Dye;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelInstance;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.data.models.model.TexturedModel;
import net.minecraft.client.renderer.item.properties.select.DisplayContext;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Blockstates, block models, item models and {@code assets/<modid>/items/*.json}. Custom geometry: design it in
 * Blockbench ({@code art/models}), export the JSON to {@code assets/<modid>/models/block/} and reference it here.
 */
public class RaveCraftModelProvider extends FabricModelProvider {
	/** Colour of an undyed grille item, lighter than on a speaker so that its holes show. */
	private static final int GRILLE_ITEM_COLOR = 0x79797C;
	private static final TextureSlot REAR = TextureSlot.create("rear");
	/** The wood whose home speakers glow, its fronts animated while the player is on. */
	private static final String GLOWING_WOOD = "block/warped_";

	/**
	 * A provider writing to {@code output}.
	 *
	 * @param output the pack the files go to
	 */
	public RaveCraftModelProvider(FabricPackOutput output) {
		super(output);
	}

	@Override
	public void generateBlockStateModels(BlockModelGenerators generators) {
		ModBlocks.speakers().forEach(block -> speaker(block, generators));
		ModBlocks.paSpeakers().forEach(block -> linkedSpeaker(block, generators));
		HomeSpeakerBlocks.all().forEach(block -> homeSpeaker(block, generators));
		mediaPlayer(generators);
		truss(generators);
		tripod(generators);
		StoneModels.generate(generators);
		for (Block machine : ModBlocks.machines()) {
			generators.createFurnace(machine, TexturedModel.ORIENTABLE_ONLY_TOP);
		}
		ModBlocks.storageBlocks().forEach(generators::createTrivialCube);
	}

	/**
	 * The blockstate and item model definition of a speaker. Its block models are hand-written Blockbench exports
	 * ({@code models/block/<id>[_on].json}). The item shows a flat 2D icon in the inventory and the 3D block model
	 * everywhere else (hand, ground, item frame), like the trident. Both tint layer / tintindex 0 (the fabric or
	 * grille) with the item's dye colour, like leather armour, and light the power LED when the item carries
	 * powered settings.
	 */
	private static void speaker(Block block, BlockModelGenerators generators) {
		Identifier off = ModelLocationUtils.getModelLocation(block);
		Identifier on = ModelLocationUtils.getModelLocation(block, "_on");
		poweredStates(block, BlockModelGenerators.plainVariant(on), BlockModelGenerators.plainVariant(off), generators);
		Item speaker = block.asItem();
		Identifier icon = flatIcon(speaker, "", "_overlay", generators.modelOutput);
		Identifier iconOn = flatIcon(speaker, "_on", "_overlay_on", generators.modelOutput);
		Dye fabricTint = dyeOr(SpeakerBlock.DEFAULT_COLOR);
		generators.itemModelOutput.accept(speaker, ItemModelUtils.select(new DisplayContext(),
				powered(ItemModelUtils.tintedModel(on, fabricTint), ItemModelUtils.tintedModel(off, fabricTint)),
				ItemModelUtils.when(ItemDisplayContext.GUI,
						powered(ItemModelUtils.tintedModel(iconOn, fabricTint), ItemModelUtils.tintedModel(icon, fabricTint)))));
	}

	private static void poweredStates(Block block, MultiVariant on, MultiVariant off, BlockModelGenerators generators) {
		generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
				.with(BlockModelGenerators.createBooleanModelDispatch(SpeakerBlock.POWERED, on, off))
				.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
	}

	/**
	 * The media player: its screen lights up with its power, on the block as on the item and its flat icon; its
	 * outputs are colour-marked only in stereo.
	 */
	private static void mediaPlayer(BlockModelGenerators generators) {
		Block player = ModBlocks.MEDIA_PLAYER;
		Identifier off = ModelLocationUtils.getModelLocation(player);
		generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(player)
				.with(PropertyDispatch.initial(SpeakerBlock.POWERED, MediaPlayerBlock.STEREO)
						.generate((powered, stereo) -> BlockModelGenerators.plainVariant(
								playerModel(player, off, powered, stereo, generators))))
				.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		Item item = player.asItem();
		generators.itemModelOutput.accept(item, ItemModelUtils.select(new DisplayContext(),
				powered(ItemModelUtils.plainModel(ModelLocationUtils.getModelLocation(player, "_on")),
						ItemModelUtils.plainModel(off)),
				ItemModelUtils.when(ItemDisplayContext.GUI, powered(
						ItemModelUtils.plainModel(plainIcon(item, "_on", generators)),
						ItemModelUtils.plainModel(plainIcon(item, "", generators))))));
	}

	/**
	 * The media player's model for one power and one layout, the two independent: the screen follows the power, the
	 * rear marks follow the layout. The hand-made model is the stereo one, off.
	 */
	private static Identifier playerModel(Block player, Identifier off, boolean powered, boolean stereo,
			BlockModelGenerators generators) {
		String suffix = (stereo ? "" : "_mono") + (powered ? "_on" : "");
		if (suffix.isEmpty()) {
			return off;
		}
		TextureMapping textures = new TextureMapping()
				.put(TextureSlot.FRONT, TextureMapping.getBlockTexture(player, powered ? "_front_on" : "_front"))
				.put(REAR, TextureMapping.getBlockTexture(player, stereo ? "_rear" : "_rear_mono"));
		return new ModelTemplate(Optional.of(off), Optional.empty(), TextureSlot.FRONT, REAR)
				.createWithSuffix(player, suffix, textures, generators.modelOutput);
	}

	/** A flat icon of one layer, {@code <item><suffix>}. */
	private static Identifier plainIcon(Item item, String suffix, BlockModelGenerators generators) {
		return ModelTemplates.FLAT_ITEM.create(ModelLocationUtils.getModelLocation(item, suffix),
				TextureMapping.layer0(TextureMapping.getItemTexture(item, suffix)), generators.modelOutput);
	}

	/**
	 * The blockstate and item model definition of a top or a sub: with or without its grille, its rear LED lit or not.
	 * Its block models are written by {@code tools/textures/linked_speakers.py}; the lit ones only change the rear.
	 */
	private static void linkedSpeaker(Block block, BlockModelGenerators generators) {
		Identifier covered = ModelLocationUtils.getModelLocation(block);
		Identifier bare = ModelLocationUtils.getModelLocation(block, "_bare");
		generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
				.with(PropertyDispatch.initial(LinkedSpeakerBlock.GRILLE, LinkedSpeakerBlock.LIT)
						.select(true, false, BlockModelGenerators.plainVariant(covered))
						.select(true, true, retextured(block, covered, "_lit", REAR, "_rear_on", generators))
						.select(false, false, BlockModelGenerators.plainVariant(bare))
						.select(false, true, retextured(block, bare, "_bare_lit", REAR, "_rear_on", generators)))
				.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		Item speaker = block.asItem();
		Identifier icon = flatIcon(speaker, "", "_overlay", generators.modelOutput);
		Identifier bareIcon = plainIcon(speaker, "_bare", generators);
		Dye tint = dyeOr(LinkedSpeakerBlock.DEFAULT_COLOR);
		generators.itemModelOutput.accept(speaker, ItemModelUtils.select(new DisplayContext(),
				covered(ItemModelUtils.tintedModel(covered, tint), ItemModelUtils.plainModel(bare)),
				ItemModelUtils.when(ItemDisplayContext.GUI,
						covered(ItemModelUtils.tintedModel(icon, tint), ItemModelUtils.plainModel(bareIcon)))));
	}

	/**
	 * The blockstate and item model definition of a home speaker, with or without its grille. Its models are
	 * hand-written ({@code models/block/<id>[_bare].json}), the grille on tint layer 0; its LED has no model of its
	 * own. The inventory shows flat icons, like the linked speakers': the grey grille tinted under its overlay, or the
	 * bare front.
	 */
	private static void homeSpeaker(Block block, BlockModelGenerators generators) {
		Identifier covered = ModelLocationUtils.getModelLocation(block);
		Identifier bare = ModelLocationUtils.getModelLocation(block, "_bare");
		Identifier bareLit = glows(block) ? ModelLocationUtils.getModelLocation(block, "_bare_lit") : bare;
		generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
				.with(block instanceof TowerSpeakerBlock ? towerHalves(block, covered, bare, bareLit)
						: PropertyDispatch.initial(LinkedSpeakerBlock.GRILLE, LinkedSpeakerBlock.LIT)
								.select(true, false, BlockModelGenerators.plainVariant(covered))
								.select(true, true, BlockModelGenerators.plainVariant(covered))
								.select(false, false, BlockModelGenerators.plainVariant(bare))
								.select(false, true, BlockModelGenerators.plainVariant(bareLit)))
				.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		Item speaker = block.asItem();
		Identifier icon = flatIcon(speaker, "", "_overlay", generators.modelOutput);
		Identifier bareIcon = plainIcon(speaker, "_bare", generators);
		Dye tint = dyeOr(((LinkedSpeakerBlock) block).defaultColor());
		generators.itemModelOutput.accept(speaker, ItemModelUtils.select(new DisplayContext(),
				covered(ItemModelUtils.tintedModel(covered, tint), ItemModelUtils.plainModel(bare)),
				ItemModelUtils.when(ItemDisplayContext.GUI,
						covered(ItemModelUtils.tintedModel(icon, tint), ItemModelUtils.plainModel(bareIcon)))));
	}

	/** Whether a home speaker's bare front flickers while its player is on: the warped ones, with an animated front. */
	private static boolean glows(Block block) {
		return ModelLocationUtils.getModelLocation(block).getPath().startsWith(GLOWING_WOOD);
	}

	/**
	 * A tower's lower half shows the whole tower, with or without its grille, its bare front lit or not; its upper
	 * half, the empty top model.
	 */
	private static PropertyDispatch<MultiVariant> towerHalves(Block block, Identifier covered, Identifier bare,
			Identifier bareLit) {
		MultiVariant top = BlockModelGenerators.plainVariant(ModelLocationUtils.getModelLocation(block, "_top"));
		var dispatch = PropertyDispatch.initial(
				TowerSpeakerBlock.HALF, LinkedSpeakerBlock.GRILLE, LinkedSpeakerBlock.LIT);
		for (boolean lit : new boolean[] {false, true}) {
			dispatch.select(DoubleBlockHalf.LOWER, true, lit, BlockModelGenerators.plainVariant(covered))
					.select(DoubleBlockHalf.LOWER, false, lit, BlockModelGenerators.plainVariant(lit ? bareLit : bare))
					.select(DoubleBlockHalf.UPPER, true, lit, top)
					.select(DoubleBlockHalf.UPPER, false, lit, top);
		}
		return dispatch;
	}

	/** The model {@code <block><suffix>}: {@code parent} with its {@code slot} face textured {@code <block><texture>}. */
	private static MultiVariant retextured(Block block, Identifier parent, String suffix, TextureSlot slot,
			String texture, BlockModelGenerators generators) {
		ModelTemplate template = new ModelTemplate(Optional.of(parent), Optional.empty(), slot);
		return BlockModelGenerators.plainVariant(template.createWithSuffix(block, suffix,
				new TextureMapping().put(slot, TextureMapping.getBlockTexture(block, texture)), generators.modelOutput));
	}

	private static ItemModel.Unbaked covered(ItemModel.Unbaked withGrille, ItemModel.Unbaked bare) {
		return ItemModelUtils.conditional(new HasGrille(), withGrille, bare);
	}

	/** The truss: one hand-written model, and a flat icon in the inventory. */
	private static void truss(BlockModelGenerators generators) {
		Block truss = ModBlocks.SPEAKER_TRUSS;
		Identifier model = ModelLocationUtils.getModelLocation(truss);
		generators.blockStateOutput.accept(
				BlockModelGenerators.createSimpleBlock(truss, BlockModelGenerators.plainVariant(model)));
		stand(truss.asItem(), model, generators);
	}

	/** The tripod: one hand-written model per part, and a flat icon in the inventory. */
	private static void tripod(BlockModelGenerators generators) {
		Block tripod = ModBlocks.SPEAKER_TRIPOD;
		generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(tripod)
				.with(PropertyDispatch.initial(TripodBlock.HEIGHT, TripodBlock.PART)
						.generate((height, part) -> BlockModelGenerators.plainVariant(
								ModelLocationUtils.getModelLocation(tripod, tripodPart(height, part))))));
		stand(tripod.asItem(), ModelLocationUtils.getModelLocation(tripod, tripodPart(1, 0)), generators);
	}

	/** The model of a part. A part above the plate never exists; it gets any model. */
	private static String tripodPart(int height, int part) {
		if (part == 0) {
			return height == 1 ? "_base_top" : "_base";
		}
		if (part < height - 1) {
			return "_mid";
		}
		return part == 1 ? "_mid_top" : "_top";
	}

	private static void stand(Item item, Identifier model, BlockModelGenerators generators) {
		Identifier icon = plainIcon(item, "", generators);
		generators.itemModelOutput.accept(item, ItemModelUtils.select(new DisplayContext(),
				ItemModelUtils.plainModel(model),
				ItemModelUtils.when(ItemDisplayContext.GUI, ItemModelUtils.plainModel(icon))));
	}

	/** A flat icon of two layers, {@code <item>} under {@code <item><overlay>}, saved as {@code <item><suffix>}. */
	private static Identifier flatIcon(Item item, String suffix, String overlay,
			BiConsumer<Identifier, ModelInstance> modelOutput) {
		return ModelTemplates.TWO_LAYERED_ITEM.create(ModelLocationUtils.getModelLocation(item, suffix),
				TextureMapping.layered(TextureMapping.getItemTexture(item), TextureMapping.getItemTexture(item, overlay)),
				modelOutput);
	}

	/**
	 * The tint of layer 0: the item's dye colour, or {@code undyed}. Item tints are ARGB: without an opaque alpha the
	 * undyed item would be invisible.
	 */
	private static Dye dyeOr(int undyed) {
		return new Dye(ARGB.opaque(undyed));
	}

	private static ItemModel.Unbaked powered(ItemModel.Unbaked onModel, ItemModel.Unbaked offModel) {
		return ItemModelUtils.conditional(new SpeakerPowered(), onModel, offModel);
	}

	@Override
	public void generateItemModels(ItemModelGenerators generators) {
		for (Item item : Stream.of(ModItems.materials(), ModItems.components(), List.of(ModItems.BLANK_MOLD, ModItems.NETWORK_TESTER),
				ModItems.molds()).flatMap(List::stream)
				.toList()) {
			generators.generateFlatItem(item, ModelTemplates.FLAT_ITEM);
		}
		dyed(generators, ModItems.SPEAKER_GRILLE, GRILLE_ITEM_COLOR);
		dyed(generators, ModItems.AUDIO_CABLE, CableMesh.UNDYED);
	}

	/** An item of two layers, whose first one takes the dye, or {@code undyed}. */
	private static void dyed(ItemModelGenerators generators, Item item, int undyed) {
		Identifier icon = flatIcon(item, "", "_overlay", generators.modelOutput);
		generators.itemModelOutput.accept(item, ItemModelUtils.tintedModel(icon, dyeOr(undyed)));
	}
}
