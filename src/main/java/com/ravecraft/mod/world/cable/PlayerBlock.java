package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.speaker.ChannelLayout;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** The block of a media player: its state shows what it does. */
public interface PlayerBlock {
	/** Whether a track plays. */
	BooleanProperty PLAYING = BooleanProperty.create("playing");
	/** Whether it plays in stereo: the layout keeps it up to date. */
	BooleanProperty STEREO = BooleanProperty.create("stereo");

	/**
	 * Whether {@code state} shows a stereo layout.
	 *
	 * @param state a block state
	 * @return true for a source showing stereo
	 */
	static boolean showsStereo(BlockState state) {
		return state.hasProperty(STEREO) && state.getValue(STEREO);
	}

	/**
	 * {@code state} showing {@code layout}, if its block shows the layout.
	 *
	 * @param state a block state
	 * @param layout the layout it plays in
	 * @return the state, stereo or not
	 */
	static BlockState showingLayout(BlockState state, ChannelLayout layout) {
		return state.hasProperty(STEREO) ? state.setValue(STEREO, layout == ChannelLayout.STEREO) : state;
	}
}
