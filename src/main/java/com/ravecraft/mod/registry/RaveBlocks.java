package com.ravecraft.mod.registry;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.block.WideSpeakerBlock;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.item.LinkedSpeakerItem;
import java.util.List;
import java.util.function.Function;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.Shapes;

/** The speakers of a rave wall: wooden boxes painted black, whose grille is on by default. */
public final class RaveBlocks {
	/** The rave sub, two blocks wide. */
	public static final Block SUB = register("rave_sub", p -> new WideSpeakerBlock(p, SpeakerKind.RAVE_SUB, Shapes.block()));
	/** The rave mid. */
	public static final Block MID = register("rave_mid",
			p -> new LinkedSpeakerBlock(p, SpeakerKind.RAVE_MID, Block.box(0, 0, 0, 16, 16, 14)));
	/** The rave high, two blocks wide and half a block high. */
	public static final Block HIGH = register("rave_high",
			p -> new WideSpeakerBlock(p, SpeakerKind.RAVE_HIGH, Block.box(0, 0, 0, 16, 8, 11)));

	private RaveBlocks() {
	}

	/**
	 * The three rave speakers, in creative tab order.
	 *
	 * @return the sub, the mid and the high
	 */
	public static List<Block> all() {
		return List.of(SUB, MID, HIGH);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> block) {
		return BlockRegistrar.register(name, block, ModBlockProperties.homeSpeaker().pushReaction(PushReaction.POPPED),
				LinkedSpeakerItem::new, new Item.Properties().component(ModDataComponents.GRILLE, true));
	}

	/** Forces class loading, hence registration. */
	public static void init() {
	}
}
