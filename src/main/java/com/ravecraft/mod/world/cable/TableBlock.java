package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.device.MixerModel;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** A block of a mixer table: it fuses with its neighbours of the same model. */
public interface TableBlock {
	/** Whether the block is the Master of its table. */
	BooleanProperty MASTER = BooleanProperty.create("master");

	/**
	 * Which mixer this block is.
	 *
	 * @return its model
	 */
	MixerModel model();
}
