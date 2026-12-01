package com.ravecraft.mod.datagen;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.block.SpeakerBlock;
import com.ravecraft.mod.block.TripodBlock;
import com.ravecraft.mod.client.item.property.HasGrille;
import com.ravecraft.mod.client.item.property.SpeakerPowered;
import com.ravecraft.mod.client.render.CableMesh;
import com.ravecraft.mod.registry.ModBlockFamilies;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModItems;
import java.util.stream.IntStream;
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
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.renderer.item.properties.select.DisplayContext;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/**
 * Blockstates, block models, item models and {@code assets/<modid>/items/*.json}. Custom geometry: design it in
 * Blockbench ({@code art/models}), export the JSON to {@code assets/<modid>/models/block/} and reference it here.
 */
public class RaveCraftModelProvider extends FabricModelProvider {
	private static final int SHALE_VARIANTS = 6;
	private static final int OIL_SHALE_VARIANTS = 8;
	private static final int NEODYMIUM_VARIANTS = 6;
	/** Colour of an undyed grille item, lighter than on a speaker so that its holes show. */
	private static final int GRILLE_ITEM_COLOR = 0x79797C;
	private static final TextureSlot REAR = TextureSlot.create("rear");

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
		ModBlocks.linkedSpeakers().forEach(block -> linkedSpeaker(block, generators));
		mediaPlayer(generators);
		truss(generators);
		tripod(generators);
		shale(generators);
		for (Block machine : ModBlocks.machines()) {
			generators.createFurnace(machine, TexturedModel.ORIENTABLE_ONLY_TOP);
		}
		randomVariants(ModBlocks.OIL_SHALE, OIL_SHALE_VARIANTS,
				TextureMapping.getBlockTexture(ModBlocks.OIL_SHALE, "_top"), generators);
		randomVariants(ModBlocks.DEEPSLATE_NEODYMIUM_ORE, NEODYMIUM_VARIANTS, null, generators);
		ModBlocks.storageBlocks().forEach(generators::createTrivialCube);
		generators.family(ModBlocks.POLISHED_SHALE).generateFor(ModBlockFamilies.POLISHED_SHALE);
		generators.family(ModBlocks.SHALE_BRICKS).generateFor(ModBlockFamilies.SHALE_BRICKS);
	}

	/**
	 * Shale: a random choice of its laminae variants on the sides per block, like oil shale, under one bedding plane
	 * texture on top and bottom; the stairs, slab and wall use {@code shale_0} on their sides, and a double slab is a
	 * random shale block.
	 */
	private static void shale(BlockModelGenerators generators) {
		MultiVariant shale = randomVariants(ModBlocks.SHALE, SHALE_VARIANTS, shaleTop(), generators);
		Material side = TextureMapping.getBlockTexture(ModBlocks.SHALE, "_0");
		TextureMapping first = new TextureMapping().put(TextureSlot.ALL, side).put(TextureSlot.SIDE, side)
				.put(TextureSlot.WALL, side).put(TextureSlot.TOP, shaleTop()).put(TextureSlot.BOTTOM, shaleTop());
		generators.new BlockFamilyProvider(first).stairs(ModBlocks.SHALE_STAIRS).wall(ModBlocks.SHALE_WALL);
		Identifier bottom = ModelTemplates.SLAB_BOTTOM.create(ModBlocks.SHALE_SLAB, first, generators.modelOutput);
		Identifier top = ModelTemplates.SLAB_TOP.create(ModBlocks.SHALE_SLAB, first, generators.modelOutput);
		generators.blockStateOutput.accept(BlockModelGenerators.createSlab(ModBlocks.SHALE_SLAB,
				BlockModelGenerators.plainVariant(bottom), BlockModelGenerators.plainVariant(top), shale));
		generators.registerSimpleItemModel(ModBlocks.SHALE_SLAB, bottom);
	}

	/** The bedding plane on top and bottom of shale, whose laminae only show on the sides. */
	private static Material shaleTop() {
		return TextureMapping.getBlockTexture(ModBlocks.SHALE, "_top");
	}

	/**
	 * A model per texture variant ({@code <id>_0} ... {@code <id>_<count-1>}), one picked at random per block with
	 * equal weights and no rotation; the item shows {@code _0}. With an end texture, the variants are columns: the
	 * variant on the sides, the end on top and bottom.
	 *
	 * @return the random variants, for reuse (double slabs)
	 */
	private static MultiVariant randomVariants(Block block, int count, @Nullable Material end,
			BlockModelGenerators generators) {
		Variant[] variants = IntStream.range(0, count).mapToObj(i -> BlockModelGenerators.plainModel(
				variantModel(block, "_" + i, end, generators))).toArray(Variant[]::new);
		MultiVariant random = BlockModelGenerators.variants(variants);
		generators.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, random));
		generators.registerSimpleItemModel(block, ModelLocationUtils.getModelLocation(block, "_0"));
		return random;
	}

	private static Identifier variantModel(Block block, String suffix, @Nullable Material end,
			BlockModelGenerators generators) {
		Material side = TextureMapping.getBlockTexture(block, suffix);
		return end == null
				? ModelTemplates.CUBE_ALL.createWithSuffix(block, suffix, TextureMapping.cube(side), generators.modelOutput)
				: ModelTemplates.CUBE_COLUMN.createWithSuffix(block, suffix, TextureMapping.column(side, end),
						generators.modelOutput);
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

	/** The media player: its screen lights up with its power, on the block as on the item and its flat icon. */
	private static void mediaPlayer(BlockModelGenerators generators) {
		Block player = ModBlocks.MEDIA_PLAYER;
		Identifier off = ModelLocationUtils.getModelLocation(player);
		MultiVariant on = retextured(player, off, "_on", TextureSlot.FRONT, generators);
		poweredStates(player, on, BlockModelGenerators.plainVariant(off), generators);
		Item item = player.asItem();
		generators.itemModelOutput.accept(item, ItemModelUtils.select(new DisplayContext(),
				powered(ItemModelUtils.plainModel(ModelLocationUtils.getModelLocation(player, "_on")),
						ItemModelUtils.plainModel(off)),
				ItemModelUtils.when(ItemDisplayContext.GUI, powered(
						ItemModelUtils.plainModel(plainIcon(item, "_on", generators)),
						ItemModelUtils.plainModel(plainIcon(item, "", generators))))));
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
						.select(true, true, retextured(block, covered, "_lit", REAR, generators))
						.select(false, false, BlockModelGenerators.plainVariant(bare))
						.select(false, true, retextured(block, bare, "_bare_lit", REAR, generators)))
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

	/** The model {@code parent} with its {@code slot} face lit: {@code <block>_<slot>_on}. */
	private static MultiVariant retextured(Block block, Identifier parent, String suffix, TextureSlot slot,
			BlockModelGenerators generators) {
		ModelTemplate template = new ModelTemplate(Optional.of(parent), Optional.empty(), slot);
		return BlockModelGenerators.plainVariant(template.createWithSuffix(block, suffix,
				new TextureMapping().put(slot, TextureMapping.getBlockTexture(block, "_" + slot.getId() + "_on")),
				generators.modelOutput));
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
