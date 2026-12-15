package com.ravecraft.mod.client.screen.widget;

import com.ravecraft.mod.core.controls.Wheel;
import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.GainScale;
import com.ravecraft.mod.core.mixer.DbStep;
import java.util.function.DoubleToIntFunction;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntToDoubleFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * A level as an upright fader: the player's progress bar stood up, off at the bottom. An amplifier's gain by default,
 * with 0 dB at the top; another {@link Scale} for a mixer. Each new step goes out at once, and the last one again on
 * release; the up and down keys move it one step.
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
	private Scale scale = Scale.AMP;
	private boolean tipped;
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

	/**
	 * The steps a fader or a knob runs through, from {@code min} (silent) to {@code max}, and where each one sits.
	 *
	 * @param min the lowest step
	 * @param max the highest step
	 * @param fraction where a step sits, 0 at {@code min} and 1 at {@code max}
	 * @param at the step at a place
	 */
	public record Scale(int min, int max, IntToDoubleFunction fraction, DoubleToIntFunction at) {
		/** An amplifier's gain. */
		public static final Scale AMP = new Scale(AmpSettings.GAIN_OFF, AmpSettings.MAX_GAIN, GainScale::fraction,
				GainScale::gain);
		/** A mixer level, in whole decibels. */
		public static final Scale DB = new Scale(DbStep.OFF, DbStep.MAX, DbStep::fraction, DbStep::at);

		/**
		 * Even steps from {@code min} to {@code max}.
		 *
		 * @param min the lowest step
		 * @param max the highest step
		 * @return the scale
		 */
		public static Scale linear(int min, int max) {
			return new Scale(min, max, value -> (double) (value - min) / (max - min),
					place -> Math.clamp(min + Math.round(place * (max - min)), min, max));
		}

		/**
		 * A step moved by {@code by} steps, kept in the scale.
		 *
		 * @param value the step
		 * @param by how many steps up
		 * @return the new step
		 */
		public int step(int value, int by) {
			return Math.clamp(value + by, min, max);
		}
	}

	/**
	 * Runs this fader through {@code value} instead of an amplifier's gain.
	 *
	 * @param value the scale
	 * @return this fader
	 */
	public AmpFader scaled(Scale value) {
		this.scale = value;
		return this;
	}

	/**
	 * Shows the label as this fader's tooltip too.
	 *
	 * @return this fader
	 */
	public AmpFader tipped() {
		tipped = true;
		updateLabel();
		return this;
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
			set(scale.step(gain, event.isUp() ? 1 : -1));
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
		set(scale.step(gain, Wheel.step(scrollY)));
		return true;
	}

	private int gainAt(double mouseY) {
		return scale.at().applyAsInt(1 - (mouseY - getY() - KNOB_H / 2.0) / (height - KNOB_H));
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
		if (tipped) {
			setTooltip(Tooltip.create(text));
		}
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		int x = getX();
		int y = getY();
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, TRACK, x + TRACK_X, y, TRACK_W, height);
		int knobY = y + (int) Math.round((height - KNOB_H) * (1 - scale.fraction().applyAsDouble(gain)));
		if (gain > scale.min()) {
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
