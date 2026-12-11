package com.ravecraft.mod.datagen;

import com.ravecraft.mod.block.AmpRear;
import com.ravecraft.mod.block.AmplifierBlock;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.client.renderer.item.properties.select.DisplayContext;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;

/**
 * The amplifiers' blockstates: a multipart of the body with its front, which follows power and signal, and of the
 * rear, which follows the mode. The two are independent, so each amp has 5 front models and 3 rear ones, not 15.
 * The body ({@code <amp>.json}) and the rear ({@code <amp>_back.json}) are written by
 * {@code tools/textures/amplifiers.py}; the other models only retexture them ({@link FaceModels}).
 */
final class AmpModels {
	private static final TextureSlot REAR = TextureSlot.create("rear");
	private static final Map<Direction, VariantMutator> TURNS = Map.of(Direction.NORTH, BlockModelGenerators.NOP,
			Direction.EAST, BlockModelGenerators.Y_ROT_90, Direction.SOUTH, BlockModelGenerators.Y_ROT_180,
			Direction.WEST, BlockModelGenerators.Y_ROT_270);

	private AmpModels() {
	}

	/**
	 * Writes the blockstate, the retextured models and the item model of {@code block}.
	 *
	 * @param block an amplifier
	 * @param generators where the models go
	 */
	static void amplifier(Block block, BlockModelGenerators generators) {
		Identifier body = ModelLocationUtils.getModelLocation(block);
		Identifier back = ModelLocationUtils.getModelLocation(block, "_back");
		FaceModels fronts = new FaceModels(block, body, Map.of(TextureSlot.FRONT, "_front"), generators);
		FaceModels rearFaces = new FaceModels(block, back, Map.of(REAR, "_rear"), generators);
		MultiVariant off = BlockModelGenerators.plainVariant(body);
		MultiVariant on = front(fronts, "");
		MultiVariant onA = front(fronts, "_a");
		MultiVariant onB = front(fronts, "_b");
		MultiVariant onAb = front(fronts, "_ab");
		Map<AmpRear, MultiVariant> rears = new EnumMap<>(AmpRear.class);
		for (AmpRear mode : AmpRear.values()) {
			rears.put(mode, BlockModelGenerators.plainVariant(rearFaces.model(REAR, rearTexture(mode))));
		}
		MultiPartGenerator parts = MultiPartGenerator.multiPart(block);
		TURNS.forEach((facing, turn) -> {
			parts.with(BlockModelGenerators.condition().term(AmplifierBlock.FACING, facing)
					.term(AmplifierBlock.POWERED, false), off.with(turn));
			lit(parts, facing, false, false, on.with(turn));
			lit(parts, facing, true, false, onA.with(turn));
			lit(parts, facing, false, true, onB.with(turn));
			lit(parts, facing, true, true, onAb.with(turn));
			rears.forEach((mode, model) -> parts.with(BlockModelGenerators.condition()
					.term(AmplifierBlock.FACING, facing).term(AmplifierBlock.MODE, mode), model.with(turn)));
		});
		generators.blockStateOutput.accept(parts);
		Item item = block.asItem();
		generators.itemModelOutput.accept(item, ItemModelUtils.select(new DisplayContext(),
				ItemModelUtils.composite(ItemModelUtils.plainModel(fronts.model(TextureSlot.FRONT, "_front_on")),
						ItemModelUtils.plainModel(back)),
				ItemModelUtils.when(ItemDisplayContext.GUI, RaveCraftModelProvider.powered(
						ItemModelUtils.plainModel(RaveCraftModelProvider.plainIcon(item, "_on", generators)),
						ItemModelUtils.plainModel(RaveCraftModelProvider.plainIcon(item, "", generators))))));
	}

	/** The front of a powered amp, with the meter of channel A moving if {@code a}, of channel B if {@code b}. */
	private static void lit(MultiPartGenerator parts, Direction facing, boolean a, boolean b, MultiVariant model) {
		parts.with(BlockModelGenerators.condition().term(AmplifierBlock.FACING, facing)
				.term(AmplifierBlock.POWERED, true).term(AmplifierBlock.SIGNAL_A, a)
				.term(AmplifierBlock.SIGNAL_B, b), model);
	}

	/** The body with its front lit, on texture {@code <amp>_front_on<signals>}. */
	private static MultiVariant front(FaceModels fronts, String signals) {
		return BlockModelGenerators.plainVariant(fronts.model(TextureSlot.FRONT, "_front_on" + signals));
	}

	/** The rear texture of a mode: the base's {@code <amp>_rear} in stereo, {@code <amp>_rear_<mode>} otherwise. */
	private static String rearTexture(AmpRear mode) {
		return mode == AmpRear.STEREO ? "_rear" : "_rear_" + mode.getSerializedName();
	}
}
