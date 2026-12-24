package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.world.cable.CableDevice;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/** A placed speaker that plays what its cables bring. */
public interface LinkedSpeaker {
	/**
	 * The kind of speaker, read from its block.
	 *
	 * @return the speaker kind
	 */
	SpeakerKind kind();

	/**
	 * Where its sound comes from.
	 *
	 * @return the centre of its cabinet
	 */
	Vec3 soundCentre();

	/**
	 * Its block, as the block entity knows it.
	 *
	 * @return the block's state
	 */
	BlockState getBlockState();

	/**
	 * Where its front looks, read from its block.
	 *
	 * @return the facing
	 */
	default Facing4 facing() {
		return CableDevice.facing(getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING));
	}
}
