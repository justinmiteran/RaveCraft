package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** A speaker or media player placed as a block, as the level hosts it. */
public interface PlacedSpeaker {
	/**
	 * Where it stands.
	 *
	 * @return its position
	 */
	BlockPos getBlockPos();

	/**
	 * The level it stands in.
	 *
	 * @return its level, null before it is placed
	 */
	@Nullable Level getLevel();

	/**
	 * Whether it is gone, broken or unloaded with its chunk.
	 *
	 * @return true when it no longer counts
	 */
	boolean isRemoved();

	/**
	 * The block it belongs to.
	 *
	 * @return its block state
	 */
	BlockState getBlockState();

	/**
	 * The kind of speaker, read from its block.
	 *
	 * @return the speaker kind, empty for a media player
	 */
	Optional<SpeakerKind> kind();

	/**
	 * The speaker's id, settings and queue.
	 *
	 * @return the speaker's data
	 */
	SpeakerData data();

	/**
	 * Replaces the speaker's data and marks the block entity changed.
	 *
	 * @param data the new data
	 */
	void setData(SpeakerData data);

	/**
	 * Sets the volume and sends it to everyone tracking the chunk: listeners read it from their own copy of the
	 * block entity (gain and range). Unlike queue changes, which only go to the screen's watchers.
	 *
	 * @param volume the new volume
	 */
	void setVolume(int volume);

	/**
	 * Sets the channel layout and sends it to everyone tracking the chunk: the network tester reads it from the
	 * client's copy of the block entity. A media player also shows it on its rear.
	 *
	 * @param layout the new layout
	 */
	void setLayout(ChannelLayout layout);

	/** Flips the power state, keeping the block's POWERED property in sync. */
	void togglePower();
}
