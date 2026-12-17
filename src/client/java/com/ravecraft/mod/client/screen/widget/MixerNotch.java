package com.ravecraft.mod.client.screen.widget;

import com.ravecraft.mod.core.controls.SliderScale;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.navigation.ScreenRectangle;

/**
 * A mixer's notched slider: a groove with a few notches and a light cap on the chosen one.
 */
public final class MixerNotch extends Slider {
	/** The slider's height. */
	public static final int HEIGHT = 9;
	private static final int GROOVE = 0xFF141418;
	private static final int CAP_LIGHT = 0xFFE8E8EC;
	private static final int CAP_DARK = 0xFF96969E;
	private static final int UNLIT = 0xFF4A3A58;
	private static final int PAD = 2;
	private static final int CAP_W = 3;
	private static final int GROOVE_Y = 4;
	/** A notch is one pixel wide. */
	private static final Track GROOVE_TRACK = new Track(false, PAD, PAD, 1);

	private final int steps;
	private final int color;
	private final IntFunction<Tooltip> tip;

	/**
	 * How a notched slider shows.
	 *
	 * @param steps how many notches, at least two
	 * @param color the lit notch's colour
	 * @param tip its tooltip for a step
	 */
	public record Look(int steps, int color, IntFunction<Tooltip> tip) {
	}

	/**
	 * A slider on step {@code value}.
	 *
	 * @param x the left edge
	 * @param y the top
	 * @param width the width
	 * @param look its notches, colour and tooltip
	 * @param value the step shown first, from 0
	 * @param onChange gets each new step
	 */
	public MixerNotch(int x, int y, int width, Look look, int value, IntConsumer onChange) {
		super(new ScreenRectangle(x, y, width, HEIGHT),
				new Kind(SliderScale.steps(0, look.steps() - 1), GROOVE_TRACK, Send.EACH_STEP), value, onChange);
		this.steps = look.steps();
		this.color = look.color();
		this.tip = look.tip();
		refresh();
	}

	@Override
	protected void refresh() {
		setTooltip(tip.apply(value()));
	}

	private double pitch() {
		return (double) (getWidth() - 2 * PAD - 1) / (steps - 1);
	}

	private int notchX(int step) {
		return getX() + PAD + (int) Math.round(step * pitch());
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		int x = getX();
		int y = getY();
		graphics.fill(x + PAD, y + GROOVE_Y, x + getWidth() - PAD, y + GROOVE_Y + 1, GROOVE);
		for (int step = 0; step < steps; step++) {
			int nx = notchX(step);
			graphics.fill(nx, y + GROOVE_Y - 2, nx + 1, y + GROOVE_Y + 3, step == value() ? color : UNLIT);
		}
		int cap = notchX(value()) - CAP_W / 2;
		graphics.fill(cap, y, cap + CAP_W, y + HEIGHT, CAP_DARK);
		graphics.fill(cap, y, cap + CAP_W - 1, y + HEIGHT - 1, CAP_LIGHT);
		graphics.fill(cap + 1, y + GROOVE_Y, cap + 2, y + GROOVE_Y + 1, color);
	}
}
