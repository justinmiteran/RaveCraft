package com.ravecraft.mod.client.screen.widget;

import com.ravecraft.mod.client.screen.SpeakerStates;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.network.payload.SpeakerStatePayload;
import com.ravecraft.mod.world.audio.SpeakerCommands.Command;
import java.util.UUID;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** The mono/stereo button of the media player's screen: hidden for every other speaker. */
public final class ModeButton {
	/** The button's width: room for the longer label, "Stéréo". */
	public static final int WIDTH = 40;

	private final Button button;
	private @Nullable ChannelLayout layout;

	/**
	 * Creates the button, hidden until a state says the speaker is a media player.
	 *
	 * @param x the button's left edge
	 * @param y the button's top
	 * @param height the button's height
	 * @param speakerId the speaker
	 */
	public ModeButton(int x, int y, int height, UUID speakerId) {
		button = Button.builder(Component.empty(),
						b -> sendNext(speakerId))
				.bounds(x, y, WIDTH, height)
				.tooltip(Tooltip.create(Component.translatable(SpeakerSprites.KEY + "layout.tooltip"))).build();
		button.visible = false;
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
	public Button widget() {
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
	 * Shows the current layout's name, or hides the button when the speaker is not a media player.
	 *
	 * @param state the speaker's latest state, or null
	 */
	public void update(@Nullable SpeakerStatePayload state) {
		layout = state == null ? null : state.layout().orElse(null);
		button.visible = layout != null;
		if (layout != null) {
			button.setMessage(Component.translatable(SpeakerSprites.KEY + "layout." + layout.id()));
		}
	}
}
