package com.ravecraft.mod.client.screen.widget;

import com.ravecraft.mod.core.controls.Wheel;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * A mixer's notched slider: a groove with a few notches and a light cap on the chosen one. Clicking or dragging moves
 * the cap to the nearest notch, as do the wheel and the left and right keys; each new step goes out at once.
 */
public final class MixerNotch extends AbstractWidget {
	/** The slider's height. */
	public static final int HEIGHT = 9;
	private static final int GROOVE = 0xFF141418;
	private static final int CAP_LIGHT = 0xFFE8E8EC;
	private static final int CAP_DARK = 0xFF96969E;
	private static final int UNLIT = 0xFF4A3A58;
	private static final int PAD = 2;
	private static final int CAP_W = 3;
	private static final int GROOVE_Y = 4;

	private final int steps;
	private final int color;
	private final IntFunction<Tooltip> tip;
	private final IntConsumer onChange;
	private int value;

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
		super(x, y, width, HEIGHT, Component.empty());
		this.steps = look.steps();
		this.color = look.color();
		this.tip = look.tip();
		this.onChange = onChange;
		this.value = value;
		setTooltip(tip.apply(value));
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		set(stepAt(event.x()));
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dx, double dy) {
		set(stepAt(event.x()));
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isLeft() || event.isRight()) {
			set(value + (event.isRight() ? 1 : -1));
			return true;
		}
		return false;
	}

	/** The wheel moves the cap one notch, up to the right. */
	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (scrollY == 0) {
			return false;
		}
		set(value + Wheel.step(scrollY));
		return true;
	}

	/** The notch nearest {@code mouseX}. */
	private int stepAt(double mouseX) {
		return (int) Math.round((mouseX - getX() - PAD) / pitch());
	}

	private double pitch() {
		return (double) (getWidth() - 2 * PAD - 1) / (steps - 1);
	}

	private int notchX(int step) {
		return getX() + PAD + (int) Math.round(step * pitch());
	}

	private void set(int next) {
		int clamped = Math.clamp(next, 0, steps - 1);
		if (clamped != value) {
			value = clamped;
			setTooltip(tip.apply(clamped));
			onChange.accept(clamped);
		}
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		int x = getX();
		int y = getY();
		graphics.fill(x + PAD, y + GROOVE_Y, x + getWidth() - PAD, y + GROOVE_Y + 1, GROOVE);
		for (int step = 0; step < steps; step++) {
			int nx = notchX(step);
			graphics.fill(nx, y + GROOVE_Y - 2, nx + 1, y + GROOVE_Y + 3, step == value ? color : UNLIT);
		}
		int cap = notchX(value) - CAP_W / 2;
		graphics.fill(cap, y, cap + CAP_W, y + HEIGHT, CAP_DARK);
		graphics.fill(cap, y, cap + CAP_W - 1, y + HEIGHT - 1, CAP_LIGHT);
		graphics.fill(cap + 1, y + GROOVE_Y, cap + 2, y + GROOVE_Y + 1, color);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
