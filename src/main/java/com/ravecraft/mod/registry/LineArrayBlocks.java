package com.ravecraft.mod.registry;

import com.ravecraft.mod.block.BumperBlock;
import com.ravecraft.mod.block.FestivalSubBlock;
import com.ravecraft.mod.block.LineModuleBlock;
import com.ravecraft.mod.item.LinkedSpeakerItem;
import java.util.List;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** The line array: the festival sub, the module and the bumper a column hangs from. */
public final class LineArrayBlocks {
	/** The festival sub, a linked speaker like the other subs, whose grille is on by default. */
	public static final Block FESTIVAL_SUB = BlockRegistrar.register("festival_sub", FestivalSubBlock::new,
			ModBlockProperties.speaker(), LinkedSpeakerItem::new,
			new Item.Properties().component(ModDataComponents.GRILLE, true));
	/** A line array module; nothing is kept on its item, so it comes back level. */
	public static final Block MODULE = BlockRegistrar.register("line_array_module", LineModuleBlock::new,
			ModBlockProperties.speaker(), LinkedSpeakerItem::new, new Item.Properties());
	/** The frame a column hangs from. */
	public static final Block BUMPER = BlockRegistrar.register("line_array_bumper", BumperBlock::new,
			ModBlockProperties.speaker(), BlockItem::new, new Item.Properties());

	private LineArrayBlocks() {
	}

	/**
	 * The module then the bumper: the line array blocks that are not linked speakers.
	 *
	 * @return the module and the bumper
	 */
	public static List<Block> all() {
		return List.of(MODULE, BUMPER);
	}

	/** Forces class loading, hence registration. */
	public static void init() {
	}
}
