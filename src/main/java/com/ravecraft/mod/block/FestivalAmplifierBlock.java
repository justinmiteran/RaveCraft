package com.ravecraft.mod.block;

import com.ravecraft.mod.core.amp.AmpModel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** The festival amplifier: an amplifier with a second pair of channels, so two more LEDs and the rear of pair C-D. */
public class FestivalAmplifierBlock extends AmplifierBlock {
	/**
	 * A festival amplifier, on, in stereo, without signal and facing north by default.
	 *
	 * @param properties the block's properties
	 */
	public FestivalAmplifierBlock(BlockBehaviour.Properties properties) {
		super(properties, AmpModel.FESTIVAL);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(LED_C, LED_D, MODE_CD);
	}
}
