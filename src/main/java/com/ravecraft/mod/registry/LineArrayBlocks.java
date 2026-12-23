package com.ravecraft.mod.registry;

import com.ravecraft.mod.block.BumperBlock;
import com.ravecraft.mod.block.FestivalSubBlock;
import com.ravecraft.mod.block.LineArrayBlock;
import com.ravecraft.mod.item.LinkedSpeakerItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.PushReaction;

/** The line array: the speaker, the festival sub and the bumper a column hangs from. */
public final class LineArrayBlocks {
	/** The festival sub, a linked speaker like the other subs, whose grille is on by default. */
	public static final Block FESTIVAL_SUB = BlockRegistrar.register("festival_sub", FestivalSubBlock::new,
			ModBlockProperties.speaker(), LinkedSpeakerItem::new,
			new Item.Properties().component(ModDataComponents.GRILLE, true));
	/** The line array speaker, whose grille is on by default. */
	public static final Block SPEAKER = BlockRegistrar.register("line_array", LineArrayBlock::new,
			ModBlockProperties.speaker(), LinkedSpeakerItem::new,
			new Item.Properties().component(ModDataComponents.GRILLE, true));
	/** The frame a column hangs from; a piston cannot push it. */
	public static final Block BUMPER = BlockRegistrar.register("line_array_bumper", BumperBlock::new,
			ModBlockProperties.speaker().pushReaction(PushReaction.IMMOVEABLE), BlockItem::new, new Item.Properties());

	private LineArrayBlocks() {
	}

	/** Forces class loading, hence registration. */
	public static void init() {
	}
}
