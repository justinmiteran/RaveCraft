package com.ravecraft.mod.client.screen.widget;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.controls.SliderScale;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** A channel's gain as an upright fader: the player's progress bar stood up, off at the bottom and 0 dB at the top. */
public final class AmpFader extends Slider {
	/** The fader's width: its knob's. */
	public static final int WIDTH = 9;
	private static final Identifier TRACK = RaveCraft.id("amplifier/fader_track");
	private static final Identifier FILL = RaveCraft.id("amplifier/fader_fill");
	private static final Identifier KNOB = RaveCraft.id("amplifier/fader_knob");
	private static final int TRACK_X = 2;
	private static final int TRACK_W = 5;
	private static final int FILL_W = 3;
	private static final int KNOB_H = 5;
	private static final Kind KIND = new Kind(SliderScale.steps(AmpSettings.GAIN_OFF, AmpSettings.MAX_GAIN),
			new Track(true, 0, 0, KNOB_H), Send.EACH_STEP);

	private final IntFunction<Component> label;

	/**
	 * A fader showing {@code gain}.
	 *
	 * @param x the left edge
	 * @param y the top
	 * @param height the height
	 * @param gain the gain shown first
	 * @param label the tooltip and narration for a gain
	 * @param onChange gets each new gain
	 */
	public AmpFader(int x, int y, int height, int gain, IntFunction<Component> label, IntConsumer onChange) {
		super(new ScreenRectangle(x, y, WIDTH, height), KIND, gain, onChange);
		this.label = label;
		refresh();
	}

	@Override
	protected void refresh() {
		setMessage(label.apply(value()));
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		int x = getX();
		int y = getY();
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, TRACK, x + TRACK_X, y, TRACK_W, height);
		int knobY = y + (int) Math.round((height - KNOB_H) * (1 - fraction()));
		if (raised()) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, FILL, x + TRACK_X + 1, knobY + KNOB_H / 2, FILL_W,
					y + height - 1 - knobY - KNOB_H / 2);
		}
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, KNOB, x, knobY, WIDTH, KNOB_H);
	}
}
