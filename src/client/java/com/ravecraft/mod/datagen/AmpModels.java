package com.ravecraft.mod.datagen;

import com.ravecraft.mod.block.AmpLed;
import com.ravecraft.mod.block.AmpRear;
import com.ravecraft.mod.block.AmplifierBlock;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.ConditionBuilder;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.client.renderer.item.properties.select.DisplayContext;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * The amplifiers' blockstates: a multipart of the body with its front, which follows power and signal, and of the
 * rear, which follows the mode. The two are independent, so each amp has 5 front models and 3 rear ones, not 15.
 * The body ({@code <amp>.json}) and the rear ({@code <amp>_back.json}) are written by
 * {@code tools/textures/amplifiers.py}; the other models only retexture them.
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
		MultiVariant off = BlockModelGenerators.plainVariant(body);
		MultiVariant on = front(block, body, "", generators);
		MultiVariant onA = front(block, body, "_a", generators);
		MultiVariant onB = front(block, body, "_b", generators);
		MultiVariant onAb = front(block, body, "_ab", generators);
		Map<AmpRear, MultiVariant> rears = Map.of(AmpRear.STEREO, BlockModelGenerators.plainVariant(back),
				AmpRear.PARALLEL, rear(block, back, AmpRear.PARALLEL, generators),
				AmpRear.BRIDGED, rear(block, back, AmpRear.BRIDGED, generators));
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
				ItemModelUtils.composite(ItemModelUtils.plainModel(ModelLocationUtils.getModelLocation(block, "_on")),
						ItemModelUtils.plainModel(back)),
				ItemModelUtils.when(ItemDisplayContext.GUI, RaveCraftModelProvider.powered(
						ItemModelUtils.plainModel(RaveCraftModelProvider.plainIcon(item, "_on", generators)),
						ItemModelUtils.plainModel(RaveCraftModelProvider.plainIcon(item, "", generators))))));
	}

	/** The front of a powered amp, with the meter of channel A moving if {@code a}, of channel B if {@code b}. */
	private static void lit(MultiPartGenerator parts, Direction facing, boolean a, boolean b, MultiVariant model) {
		ConditionBuilder condition = BlockModelGenerators.condition().term(AmplifierBlock.FACING, facing)
				.term(AmplifierBlock.POWERED, true);
		parts.with(led(led(condition, AmplifierBlock.LED_A, a), AmplifierBlock.LED_B, b), model);
	}

	/**
	 * {@code condition}, with the LED {@code led} showing a moving meter if {@code lit}, else off.
	 * shortcut: clip and protect show the signal front until they get their own textures.
	 */
	private static ConditionBuilder led(ConditionBuilder condition, EnumProperty<AmpLed> led, boolean lit) {
		return lit ? condition.term(led, AmpLed.SIGNAL, AmpLed.CLIP, AmpLed.PROTECT) : condition.term(led, AmpLed.OFF);
	}

	/** The body with its front lit: {@code <amp>_on<signals>}, on texture {@code <amp>_front_on<signals>}. */
	private static MultiVariant front(Block block, Identifier body, String signals, BlockModelGenerators generators) {
		return retexture(block, body, "_on" + signals, TextureSlot.FRONT, "_front_on" + signals, generators);
	}

	/** The rear of a mode: {@code <amp>_back_<mode>}, on texture {@code <amp>_rear_<mode>}. */
	private static MultiVariant rear(Block block, Identifier back, AmpRear mode, BlockModelGenerators generators) {
		String suffix = "_" + mode.getSerializedName();
		return retexture(block, back, "_back" + suffix, REAR, "_rear" + suffix, generators);
	}

	private static MultiVariant retexture(Block block, Identifier parent, String suffix, TextureSlot slot,
			String texture, BlockModelGenerators generators) {
		ModelTemplate template = new ModelTemplate(Optional.of(parent), Optional.empty(), slot);
		return BlockModelGenerators.plainVariant(template.createWithSuffix(block, suffix,
				new TextureMapping().put(slot, TextureMapping.getBlockTexture(block, texture)), generators.modelOutput));
	}
}
