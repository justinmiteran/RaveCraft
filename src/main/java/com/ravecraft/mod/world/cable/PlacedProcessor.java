package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.processor.ProcessorSettings;
import net.minecraft.core.BlockPos;

/** A system processor placed as a block, as the cable network and its screen see it. */
public interface PlacedProcessor {
	/**
	 * Where it stands.
	 *
	 * @return its position
	 */
	BlockPos getBlockPos();

	/**
	 * What is set on it.
	 *
	 * @return its settings
	 */
	ProcessorSettings settings();
}
