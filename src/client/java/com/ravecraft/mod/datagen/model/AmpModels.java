package com.ravecraft.mod.datagen.model;

import static com.ravecraft.mod.datagen.model.ItemModels.handAndIcon;
import static com.ravecraft.mod.datagen.model.ItemModels.plain;
import static com.ravecraft.mod.datagen.model.ItemModels.powered;
import static com.ravecraft.mod.datagen.model.Models.ON;

import com.ravecraft.mod.block.AmpLed;
import com.ravecraft.mod.block.AmpRear;
import com.ravecraft.mod.block.AmplifierBlock;
import com.ravecraft.mod.block.ProcessorBlock;
import com.ravecraft.mod.block.SplitterBlock;
import java.util.EnumMap;
import java.util.HashMap;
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
 * back, which follows the mode. The two are independent, so each amp has 17 front models (off, and one per pair of
 * channel LEDs when on) and 3 back ones.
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
		FaceModels frontFaces = models.faces(block, body, Map.of(TextureSlot.FRONT, "_front"));
		FaceModels backFaces = models.faces(block, back, Map.of(TextureSlot.BACK, "_back"));
		MultiVariant off = Models.variant(body);
		Map<String, MultiVariant> fronts = new HashMap<>();
		for (AmpLed a : AmpLed.values()) {
			for (AmpLed b : AmpLed.values()) {
				fronts.put(leds(a, b), Models.variant(
						frontFaces.model(TextureSlot.FRONT, "_front_on" + leds(a, b))));
			}
		}
		Map<AmpRear, MultiVariant> backs = new EnumMap<>(AmpRear.class);
		for (AmpRear mode : AmpRear.values()) {
			backs.put(mode, Models.variant(backFaces.model(TextureSlot.BACK, backTexture(mode))));
		}
		MultiPartGenerator parts = MultiPartGenerator.multiPart(block);
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			VariantMutator turn = turn(facing);
			parts.with(BlockModelGenerators.condition().term(AmplifierBlock.FACING, facing)
					.term(AmplifierBlock.POWERED, false), off.with(turn));
			lit(parts, facing, fronts, turn);
			backs.forEach((mode, model) -> parts.with(BlockModelGenerators.condition()
					.term(AmplifierBlock.FACING, facing).term(AmplifierBlock.MODE, mode), model.with(turn)));
		}
		models.generators().blockStateOutput.accept(parts);
		Item item = block.asItem();
		Identifier quiet = frontFaces.model(TextureSlot.FRONT, "_front_on" + leds(AmpLed.OFF, AmpLed.OFF));
		models.item(item, handAndIcon(ItemModelUtils.composite(plain(quiet), plain(back)),
				powered(plain(models.icon(item, ON)), plain(models.icon(item, "")))));
	}

	/**
	 * Writes the blockstate and item model of the system processor: one model, written by
	 * {@code tools/textures/amplifiers.py}, turned to its facing, and a flat icon in the inventory.
	 *
	 * @param block the processor
	 */
	void processor(Block block) {
		Identifier model = Models.model(block);
		MultiVariant whole = Models.variant(model);
		MultiPartGenerator parts = MultiPartGenerator.multiPart(block);
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			parts.with(BlockModelGenerators.condition().term(ProcessorBlock.FACING, facing), whole.with(turn(facing)));
		}
		models.generators().blockStateOutput.accept(parts);
		Item item = block.asItem();
		models.item(item, handAndIcon(plain(model), plain(models.icon(item, ""))));
	}

	// shortcut: the splitter wears the compact amp's quiet body and back, LEDs not drawn, until its own textures (Task 8).
	/**
	 * Writes the blockstate and item model of the line splitter.
	 *
	 * @param block the splitter
	 * @param body the block whose quiet body and back it shows for now
	 */
	void splitter(Block block, Block body) {
		MultiVariant front = Models.variant(Models.model(body));
		MultiVariant back = Models.variant(Models.model(body, "_back"));
		MultiPartGenerator parts = MultiPartGenerator.multiPart(block);
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			VariantMutator turn = turn(facing);
			parts.with(BlockModelGenerators.condition().term(SplitterBlock.FACING, facing), front.with(turn));
			parts.with(BlockModelGenerators.condition().term(SplitterBlock.FACING, facing), back.with(turn));
		}
		models.generators().blockStateOutput.accept(parts);
		models.item(block.asItem(), ItemModelUtils.composite(plain(Models.model(body)), plain(Models.model(body, "_back"))));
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

	/** The fronts of a powered amp facing {@code facing}, one per pair of channel LEDs. */
	private static void lit(MultiPartGenerator parts, Direction facing, Map<String, MultiVariant> fronts,
			VariantMutator turn) {
		for (AmpLed a : AmpLed.values()) {
			for (AmpLed b : AmpLed.values()) {
				parts.with(BlockModelGenerators.condition().term(AmplifierBlock.FACING, facing)
						.term(AmplifierBlock.POWERED, true).term(AmplifierBlock.LED_A, a).term(AmplifierBlock.LED_B, b),
						fronts.get(leds(a, b)).with(turn));
			}
		}
	}

	/** The suffix of the LEDs {@code a} and {@code b}: {@code _<a>_<b>}. */
	private static String leds(AmpLed a, AmpLed b) {
		return "_" + a.getSerializedName() + "_" + b.getSerializedName();
	}

	/** The back texture of a mode: the base's {@code <amp>_back} in stereo, {@code <amp>_back_<mode>} otherwise. */
	private static String backTexture(AmpRear mode) {
		return mode == AmpRear.STEREO ? "_back" : "_back_" + mode.getSerializedName();
	}
}
