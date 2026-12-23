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
import com.ravecraft.mod.core.amp.AmpSettings;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.ConditionBuilder;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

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

	/**
	 * Writes the blockstate and item model of the festival amplifier: its body, whose front follows power, the back of
	 * each pair, which follows that pair's mode, and each channel's meter, shown over the dark front while its LED is
	 * lit. The models are written by {@code tools/textures/amplifiers.py}; the others only retexture them.
	 *
	 * @param block the festival amplifier
	 */
	void festival(Block block) {
		Identifier body = Models.model(block);
		Identifier lit = models.withFaceOn(block, body, TextureSlot.FRONT);
		Map<UnaryOperator<ConditionBuilder>, MultiVariant> shown = new LinkedHashMap<>();
		shown.put(c -> c.term(AmplifierBlock.POWERED, false), Models.variant(body));
		shown.put(c -> c.term(AmplifierBlock.POWERED, true), Models.variant(lit));
		pairBacks(block, shown);
		meters(block, shown);
		MultiPartGenerator parts = MultiPartGenerator.multiPart(block);
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			shown.forEach((when, model) -> parts.with(when.apply(BlockModelGenerators.condition().term(AmplifierBlock.FACING, facing)),
					model.with(turn(facing))));
		}
		models.generators().blockStateOutput.accept(parts);
		Item item = block.asItem();
		models.item(item, handAndIcon(ItemModelUtils.composite(plain(lit), plain(Models.model(block, "_back_ab")),
				plain(Models.model(block, "_back_cd"))), powered(plain(models.icon(item, ON)), plain(models.icon(item, "")))));
	}

	/** The back of pair A-B, following {@code MODE}, and of pair C-D, following {@code MODE_CD}. */
	private void pairBacks(Block block, Map<UnaryOperator<ConditionBuilder>, MultiVariant> shown) {
		List<EnumProperty<AmpRear>> modes = List.of(AmplifierBlock.MODE, AmplifierBlock.MODE_CD);
		for (int pair = 0; pair < modes.size(); pair++) {
			Identifier back = Models.model(block, pair == 0 ? "_back_ab" : "_back_cd");
			FaceModels faces = models.faces(block, back, Map.of(TextureSlot.BACK, "_back"));
			for (AmpRear mode : AmpRear.values()) {
				EnumProperty<AmpRear> rear = modes.get(pair);
				shown.put(c -> c.term(rear, mode),
						Models.variant(faces.model(TextureSlot.BACK, backTexture(mode))));
			}
		}
	}

	/** Each channel's meter, in the look of its LED, while that LED is lit; the dark front shows it otherwise. */
	private void meters(Block block, Map<UnaryOperator<ConditionBuilder>, MultiVariant> shown) {
		for (int channel = 0; channel < AmpSettings.MAX_CHANNELS; channel++) {
			Identifier meter = Models.model(block, "_meter_" + (char) ('a' + channel));
			FaceModels faces = models.faces(block, meter, Map.of(TextureSlot.FRONT, "_front"));
			for (AmpLed led : AmpLed.values()) {
				if (led != AmpLed.OFF) {
					EnumProperty<AmpLed> property = AmplifierBlock.ledProperty(channel);
					shown.put(c -> c.term(property, led),
							Models.variant(faces.model(TextureSlot.FRONT, "_front_" + led.getSerializedName())));
				}
			}
		}
	}

	/**
	 * Writes the blockstate and item model of the line splitter: its dark body, and each LED, shown lit over it while
	 * its block state is on. The models are written by {@code tools/textures/amplifiers.py}.
	 *
	 * @param block the splitter
	 */
	void splitter(Block block) {
		Identifier body = Models.model(block);
		List<BooleanProperty> leds = new ArrayList<>(List.of(SplitterBlock.INPUT));
		leds.addAll(SplitterBlock.OUTPUTS);
		MultiPartGenerator parts = MultiPartGenerator.multiPart(block);
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			VariantMutator turn = turn(facing);
			parts.with(BlockModelGenerators.condition().term(SplitterBlock.FACING, facing), Models.variant(body).with(turn));
			for (BooleanProperty led : leds) {
				parts.with(BlockModelGenerators.condition().term(SplitterBlock.FACING, facing).term(led, true),
						Models.variant(Models.model(block, "_" + led.getName())).with(turn));
			}
		}
		models.generators().blockStateOutput.accept(parts);
		Item item = block.asItem();
		models.item(item, handAndIcon(plain(body), plain(models.icon(item, ""))));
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
