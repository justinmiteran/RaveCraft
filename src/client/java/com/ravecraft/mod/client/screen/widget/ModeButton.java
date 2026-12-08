package com.ravecraft.mod.client.screen.widget;

import com.ravecraft.mod.client.screen.SpeakerStates;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.network.payload.SpeakerStatePayload;
import com.ravecraft.mod.world.audio.SpeakerCommands.Command;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * The mono/stereo button of the media player's screen, hidden for every other speaker: a disc for mono, the disc
 * split into the left and right outputs' colours for stereo, the layout's name as its tooltip.
 */
public final class ModeButton {
	private final IconButton button;
	private @Nullable ChannelLayout layout;

	/**
	 * Creates the button, hidden until a state says the speaker is a media player.
	 *
	 * @param x the button's left edge
	 * @param y the button's top
	 * @param size the button's side
	 * @param speakerId the speaker
	 */
	public ModeButton(int x, int y, int size, UUID speakerId) {
		button = new IconButton(x, y, size, SpeakerSprites.LAYOUT_MONO, label(ChannelLayout.MONO),
				() -> sendNext(speakerId));
		button.visible = false;
	}

	private static Component label(ChannelLayout layout) {
		return Component.translatable(SpeakerSprites.KEY + "layout." + layout.id());
	}

	private void sendNext(UUID speakerId) {
		if (layout != null) {
			SpeakerStates.send(speakerId, Command.LAYOUT, layout.next().ordinal());
		}
	}

	/**
	 * The vanilla button, to add to the screen.
	 *
	 * @return the button
	 */
	public IconButton widget() {
		return button;
	}

	/**
	 * Whether the button is shown.
	 *
	 * @return true for the media player
	 */
	public boolean visible() {
		return button.visible;
	}

	/**
	 * Shows the current layout's icon, or hides the button when the speaker is not a media player.
	 *
	 * @param state the speaker's latest state, or null
	 */
	public void update(@Nullable SpeakerStatePayload state) {
		layout = state == null ? null : state.layout().orElse(null);
		button.visible = layout != null;
		if (layout != null) {
			button.show(layout == ChannelLayout.STEREO ? SpeakerSprites.LAYOUT_STEREO : SpeakerSprites.LAYOUT_MONO,
					label(layout));
		}
	}
}
