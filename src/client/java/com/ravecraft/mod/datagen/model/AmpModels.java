package com.ravecraft.mod.datagen.model;

import static com.ravecraft.mod.datagen.model.ItemModels.handAndIcon;
import static com.ravecraft.mod.datagen.model.ItemModels.plain;
import static com.ravecraft.mod.datagen.model.ItemModels.powered;
import static com.ravecraft.mod.datagen.model.Models.ON;

import com.ravecraft.mod.block.AmpRear;
import com.ravecraft.mod.block.AmplifierBlock;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * The amplifiers' blockstates: a multipart of the body with its front, which follows power and signal, and of the
 * back, which follows the mode. The two are independent, so each amp has 5 front models and 3 back ones, not 15.
 * The body ({@code <amp>.json}) and the back ({@code <amp>_back.json}) are written by
 * {@code tools/textures/amplifiers.py}; the other models only retexture them ({@link FaceModels}).
 */
final class AmpModels {

	private final Models models;

	AmpModels(Models models) {
		this.models = models;
	}

	/**
	 * Writes the blockstate, the retextured models and the item model of {@code block}.
	 *
	 * @param block an amplifier
	 */
	void amplifier(Block block) {
		Identifier body = Models.model(block);
		Identifier back = Models.model(block, "_back");
		FaceModels fronts = models.faces(block, body, Map.of(TextureSlot.FRONT, "_front"));
		FaceModels backFaces = models.faces(block, back, Map.of(TextureSlot.BACK, "_back"));
		MultiVariant off = Models.variant(body);
		MultiVariant on = front(fronts, "");
		MultiVariant onA = front(fronts, "_a");
		MultiVariant onB = front(fronts, "_b");
		MultiVariant onAb = front(fronts, "_ab");
		Map<AmpRear, MultiVariant> rears = new EnumMap<>(AmpRear.class);
		for (AmpRear mode : AmpRear.values()) {
			rears.put(mode, Models.variant(backFaces.model(TextureSlot.BACK, backTexture(mode))));
		}
		MultiPartGenerator parts = MultiPartGenerator.multiPart(block);
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			VariantMutator turn = turn(facing);
			parts.with(BlockModelGenerators.condition().term(AmplifierBlock.FACING, facing)
					.term(AmplifierBlock.POWERED, false), off.with(turn));
			lit(parts, facing, false, false, on.with(turn));
			lit(parts, facing, true, false, onA.with(turn));
			lit(parts, facing, false, true, onB.with(turn));
			lit(parts, facing, true, true, onAb.with(turn));
			rears.forEach((mode, model) -> parts.with(BlockModelGenerators.condition()
					.term(AmplifierBlock.FACING, facing).term(AmplifierBlock.MODE, mode), model.with(turn)));
		}
		models.generators().blockStateOutput.accept(parts);
		Item item = block.asItem();
		models.item(item, handAndIcon(
				ItemModelUtils.composite(plain(fronts.model(TextureSlot.FRONT, "_front_on")), plain(back)),
				powered(plain(models.icon(item, ON)), plain(models.icon(item, "")))));
	}

	/** The rotation of a model facing north to {@code facing}. */
	private static VariantMutator turn(Direction facing) {
		return switch (facing) {
			case EAST -> BlockModelGenerators.Y_ROT_90;
			case SOUTH -> BlockModelGenerators.Y_ROT_180;
			case WEST -> BlockModelGenerators.Y_ROT_270;
			default -> BlockModelGenerators.NOP;
		};
	}

	/** The front of a powered amp, with the meter of channel A moving if {@code a}, of channel B if {@code b}. */
	private static void lit(MultiPartGenerator parts, Direction facing, boolean a, boolean b, MultiVariant model) {
		parts.with(BlockModelGenerators.condition().term(AmplifierBlock.FACING, facing)
				.term(AmplifierBlock.POWERED, true).term(AmplifierBlock.SIGNAL_A, a)
				.term(AmplifierBlock.SIGNAL_B, b), model);
	}

	/** The body with its front lit, on texture {@code <amp>_front_on<signals>}. */
	private static MultiVariant front(FaceModels fronts, String signals) {
		return Models.variant(fronts.model(TextureSlot.FRONT, "_front_on" + signals));
	}

	/** The back texture of a mode: the base's {@code <amp>_back} in stereo, {@code <amp>_back_<mode>} otherwise. */
	private static String backTexture(AmpRear mode) {
		return mode == AmpRear.STEREO ? "_back" : "_back_" + mode.getSerializedName();
	}
}
