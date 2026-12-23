package com.ravecraft.mod.registry;

import com.ravecraft.mod.block.AmplifierBlock;
import com.ravecraft.mod.block.ProcessorBlock;
import com.ravecraft.mod.block.SplitterBlock;
import com.ravecraft.mod.core.amp.AmpModel;
import java.util.List;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** The amplifier blocks, one per {@link AmpModel}, the system processor and the line splitter. */
public final class AmpBlocks {
	public static final Block COMPACT = amplifier(AmpModel.COMPACT);
	public static final Block TOURING = amplifier(AmpModel.TOURING);
	/** The system processor, which splits and filters a signal before the amplifiers; its item keeps its settings. */
	public static final Block SYSTEM_PROCESSOR = BlockRegistrar.register("system_processor", ProcessorBlock::new,
			ModBlockProperties.speaker(), BlockItem::new, new Item.Properties().stacksTo(1));
	/** The line splitter, which copies a line signal to four outputs. */
	public static final Block LINE_SPLITTER = BlockRegistrar.register("line_splitter", SplitterBlock::new,
			ModBlockProperties.speaker(), BlockItem::new, new Item.Properties());

	private AmpBlocks() {
	}

	/**
	 * The amplifiers, in creative tab order: the blocks the amplifier block entity type covers.
	 *
	 * @return the compact then the touring amplifier
	 */
	public static List<Block> all() {
		return List.of(COMPACT, TOURING);
	}

	/** Forces class loading, hence registration. */
	public static void init() {
	}

	/** Registers an amplifier under its model's id. */
	private static Block amplifier(AmpModel model) {
		return BlockRegistrar.register(model.id(), p -> new AmplifierBlock(p, model), ModBlockProperties.speaker(),
				BlockItem::new, new Item.Properties().stacksTo(1));
	}
}
