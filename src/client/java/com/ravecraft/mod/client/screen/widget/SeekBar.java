package com.ravecraft.mod.client.screen.widget;

import com.ravecraft.mod.core.controls.SliderScale;
import java.util.List;
import java.util.Optional;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;

/**
 * The progress bar of the current track. Dragging the knob only moves it here; the position goes out on release. It is
 * off while the track's length is unknown or the speaker is off.
 */
final class SeekBar extends Slider {
	/** How far around the bar the mouse still catches it. */
	private static final int MARGIN_X = 2;
	private static final int MARGIN_Y = 3;
	private static final float OFF_ALPHA = 0.4F;
	private static final Kind KIND = new Kind(SliderScale.track(0),
			new Track(false, MARGIN_X, MARGIN_X, SpeakerSprites.KNOB_W), Send.ON_RELEASE);

	private long durationMs;
	private boolean loaded;

	/** A bar {@code w} pixels wide at {@code (x, y)}; {@code onSeek} gets the position to go to, in milliseconds. */
	SeekBar(int x, int y, int w, IntConsumer onSeek) {
		super(new ScreenRectangle(x - MARGIN_X, y - MARGIN_Y, w + 2 * MARGIN_X, SpeakerSprites.BAR_H + 2 * MARGIN_Y),
				KIND, 0, onSeek);
		active = false;
	}

	/**
	 * Follows the player, each frame.
	 *
	 * @param positionMs where the track is
	 * @param durationMs its length, or -1 when unknown
	 * @param loaded whether there is a current track
	 * @param powered whether the speaker is on
	 */
	void follow(long positionMs, long durationMs, boolean loaded, boolean powered) {
		this.durationMs = durationMs;
		this.loaded = loaded;
		active = durationMs > 0 && powered;
		SliderScale track = SliderScale.track(durationMs);
		rescale(track);
		if (!dragging()) {
			show(track.clamp(positionMs));
		}
	}

	/** The position to show for a track at {@code positionMs}: the knob's during a drag. */
	long shown(long positionMs) {
		return dragging() ? value() : positionMs;
	}

	@Override
	protected void refresh() {
		setMessage(label(value()));
	}

	private Component label(long ms) {
		return Component.translatable(SpeakerSprites.KEY + "time_of", PlayerBand.time(ms), PlayerBand.time(durationMs));
	}

	@Override
	public void playDownSound(SoundManager soundManager) {
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		boolean known = durationMs > 0;
		float knob = active ? 1.0F : OFF_ALPHA;
		SpeakerSprites.copperBar(graphics, getX() + MARGIN_X, getY() + MARGIN_Y, width - 2 * MARGIN_X,
				new SpeakerSprites.Bar((float) fraction(), known, loaded ? knob : 0));
		if (known && (dragging() || isHovered())) {
			graphics.setTooltipForNextFrame(Minecraft.getInstance().font,
					List.of(label(dragging() ? value() : valueAt(mouseX, mouseY))), Optional.empty(), mouseX, mouseY);
		}
	}
}
