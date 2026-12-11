package com.ravecraft.mod.client.screen.widget;

import com.ravecraft.mod.core.controls.Wheel;
import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.GainScale;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * A channel's gain as an upright fader: the player's progress bar stood up, off at the bottom and 0 dB at the top.
 * Each new step goes out at once, and the last one again on release; the up and down keys move it one step.
 */
public final class AmpFader extends AbstractWidget {
	/** The fader's width: its knob's. */
	public static final int WIDTH = 9;
	private static final Identifier TRACK = RaveCraft.id("amplifier/fader_track");
	private static final Identifier FILL = RaveCraft.id("amplifier/fader_fill");
	private static final Identifier KNOB = RaveCraft.id("amplifier/fader_knob");
	private static final int TRACK_X = 2;
	private static final int TRACK_W = 5;
	private static final int FILL_W = 3;
	private static final int KNOB_H = 5;

	private final IntFunction<Component> label;
	private final IntConsumer onChange;
	private int gain;
	private boolean dragging;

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
		super(x, y, WIDTH, height, Component.empty());
		this.label = label;
		this.onChange = onChange;
		this.gain = gain;
		updateLabel();
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		dragging = true;
		set(gainAt(event.y()));
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dx, double dy) {
		if (dragging) {
			set(gainAt(event.y()));
		}
	}

	@Override
	public void onRelease(MouseButtonEvent event) {
		if (dragging) {
			dragging = false;
			onChange.accept(gain);
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isUp() || event.isDown()) {
			set(Mth.clamp(gain + (event.isUp() ? 1 : -1), AmpSettings.GAIN_OFF, AmpSettings.MAX_GAIN));
			return true;
		}
		return false;
	}

	/** The wheel moves the gain one step per notch, up to raise it. */
	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (scrollY == 0) {
			return false;
		}
		set(Mth.clamp(gain + Wheel.step(scrollY), AmpSettings.GAIN_OFF, AmpSettings.MAX_GAIN));
		return true;
	}

	private int gainAt(double mouseY) {
		return GainScale.gain(1 - (mouseY - getY() - KNOB_H / 2.0) / (height - KNOB_H));
	}

	private void set(int value) {
		if (value != gain) {
			gain = value;
			updateLabel();
			onChange.accept(value);
		}
	}

	private void updateLabel() {
		Component text = label.apply(gain);
		setMessage(text);
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		int x = getX();
		int y = getY();
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, TRACK, x + TRACK_X, y, TRACK_W, height);
		int knobY = y + (int) Math.round((height - KNOB_H) * (1 - GainScale.fraction(gain)));
		if (gain > AmpSettings.GAIN_OFF) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, FILL, x + TRACK_X + 1, knobY + KNOB_H / 2, FILL_W,
					y + height - 1 - knobY - KNOB_H / 2);
		}
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, KNOB, x, knobY, WIDTH, KNOB_H);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
