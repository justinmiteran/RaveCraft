package com.ravecraft.mod.client.screen.widget;

import com.ravecraft.mod.client.screen.SpeakerStates;
import com.ravecraft.mod.core.controls.SliderScale;
import com.ravecraft.mod.core.speaker.SpeakerSettings;
import com.ravecraft.mod.world.audio.SpeakerCommands.Command;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/** The speaker's volume, 0–100, as a speaker icon followed by a copper bar with a knob. */
public final class VolumeSlider extends Slider {
	private static final int NOTCH = 5;
	/** The track starts after the speaker icon and a small gap. */
	private static final int TRACK_X = SpeakerSprites.ICON + 5;
	private static final Kind KIND = new Kind(
			new SliderScale(SpeakerSettings.MIN_VOLUME, SpeakerSettings.MAX_VOLUME, NOTCH),
			new Track(false, TRACK_X, 0, SpeakerSprites.KNOB_W), Send.THROTTLED);

	/**
	 * The volume slider of speaker {@code speakerId}.
	 *
	 * @param place its place and size
	 * @param speakerId the speaker
	 */
	public VolumeSlider(ScreenRectangle place, UUID speakerId) {
		super(place, KIND, SpeakerSettings.DEFAULT_VOLUME,
				volume -> SpeakerStates.send(speakerId, Command.VOLUME, volume));
		refresh();
	}

	/**
	 * The volume the server reports, shown unless the player has just moved the slider.
	 *
	 * @param serverVolume the volume the server reports
	 */
	public void sync(int serverVolume) {
		if (!held() && serverVolume != value()) {
			show(serverVolume);
		}
	}

	@Override
	protected void refresh() {
		Component label = Component.translatable(SpeakerSprites.KEY + "volume", value());
		setMessage(label);
		setTooltip(Tooltip.create(label));
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SpeakerSprites.VOLUME, getX(),
				getY() + (height - SpeakerSprites.ICON) / 2, SpeakerSprites.ICON, SpeakerSprites.ICON, active ? 1.0F : 0.4F);
		SpeakerSprites.copperBar(graphics, getX() + TRACK_X, getY() + (height - SpeakerSprites.BAR_H) / 2,
				width - TRACK_X, new SpeakerSprites.Bar((float) fraction(), true, 1.0F));
	}
}
