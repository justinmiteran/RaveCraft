package com.ravecraft.mod.registry;

import com.ravecraft.mod.block.MixerBlock;
import com.ravecraft.mod.core.cable.device.MixerModel;
import java.util.List;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** The mixer blocks, one per model. */
public final class MixerBlocks {
	public static final Block ANALOG = BlockRegistrar.register("analog_mixer", p -> new MixerBlock(p, MixerModel.ANALOG),
			ModBlockProperties.speaker(), BlockItem::new, new Item.Properties());
	public static final Block DIGITAL = BlockRegistrar.register("digital_mixer", p -> new MixerBlock(p, MixerModel.DIGITAL),
			ModBlockProperties.speaker(), BlockItem::new, new Item.Properties());

	private MixerBlocks() {
	}

	/**
	 * Every mixer block.
	 *
	 * @return the blocks
	 */
	public static List<Block> all() {
		return List.of(ANALOG, DIGITAL);
	}

	/** Forces class loading, hence registration. */
	public static void init() {
	}
}
