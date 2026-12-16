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
 * A mixer's rotary knob: a light grey body with a dark pointer, ringed by nine dots lit in its role's colour up to its
 * value. Dragging up or down turns it, as do the wheel and the up and down keys; each new step goes out at once, and the
 * last one again on release. Its tooltip names it, gives its value and says what it does.
 */
public final class MixerKnob extends AbstractWidget {
	/** The knob's cell, square. */
	public static final int SIZE = 13;
	/** The pixels a drag runs to turn the knob from end to end. */
	private static final double DRAG_PX = 80;
	private static final int[][] DOTS = {{1, 10}, {0, 7}, {1, 3}, {3, 1}, {6, 0}, {9, 1}, {11, 3}, {12, 7}, {11, 10}};
	/** Where the pointer ends inside the body, for each dot. */
	private static final int[][] TIPS = {{1, 7}, {0, 4}, {1, 1}, {2, 0}, {4, 0}, {6, 0}, {7, 1}, {8, 4}, {7, 7}};
	private static final String[] BODY = {"..hhhhh..", ".hhhhhmm.", "hhhmmmmmd", "hhmmmmmmd", "hmmmmmmmd", "hmmmmmmdd",
		"hmmmmmddd", ".mmdddddd", "..ddddd.."};
	private static final int HIGH = 0xFFE8E8EC;
	private static final int MID = 0xFFC6C6CC;
	private static final int DARK = 0xFF96969E;
	private static final int POINTER = 0xFF2E2E34;
	private static final int BODY_DX = 2;
	private static final int CENTRE = 6;
	private static final double DIM = 0.38;

	private final Role role;
	private final IntFunction<Tooltip> tip;
	private final IntConsumer onChange;
	private int value;
	private double dragFrom;
	private double dragFraction;
	private boolean dragging;

	/**
	 * What a knob sets: the colour of its dots and the steps it runs through.
	 *
	 * @param color the dots' colour
	 * @param scale the steps
	 */
	public record Role(int color, AmpFader.Scale scale) {
	}

	/**
	 * A knob showing {@code value}.
	 *
	 * @param x the left edge
	 * @param y the top
	 * @param role its colour and steps
	 * @param value the value shown first
	 * @param tip its tooltip for a value
	 * @param onChange gets each new value
	 */
	public MixerKnob(int x, int y, Role role, int value, IntFunction<Tooltip> tip, IntConsumer onChange) {
		super(x, y, SIZE, SIZE, Component.empty());
		this.role = role;
		this.tip = tip;
		this.onChange = onChange;
		this.value = value;
		setTooltip(tip.apply(value));
	}

	/**
	 * A two-line tooltip: the control's name and value, then what it does, in grey.
	 *
	 * @param line the name and value
	 * @param hint what it does
	 * @return the tooltip
	 */
	public static Tooltip tip(Component line, Component hint) {
		return Tooltip.create(lines(line, hint));
	}

	/**
	 * A control's name and value, then on a second line what it does, in grey.
	 *
	 * @param line the name and value
	 * @param hint what it does
	 * @return the two lines
	 */
	public static Component lines(Component line, Component hint) {
		return Component.empty().append(line).append("\n").append(hint.copy().withColor(DARK));
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		dragging = true;
		dragFrom = event.y();
		dragFraction = role.scale().fraction().applyAsDouble(value);
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dx, double dy) {
		if (dragging) {
			set(role.scale().at().applyAsInt(dragFraction + (dragFrom - event.y()) / DRAG_PX));
		}
	}

	@Override
	public void onRelease(MouseButtonEvent event) {
		if (dragging) {
			dragging = false;
			onChange.accept(value);
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isUp() || event.isDown()) {
			set(role.scale().step(value, event.isUp() ? 1 : -1));
			return true;
		}
		return false;
	}

	/** The wheel turns the knob one step per notch, up to raise it. */
	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (scrollY == 0) {
			return false;
		}
		set(role.scale().step(value, Wheel.step(scrollY)));
		return true;
	}

	private void set(int next) {
		if (next != value) {
			value = next;
			onChange.accept(next);
			setTooltip(tip.apply(next));
		}
	}

	/**
	 * Turns the knob to a value set elsewhere, without reporting a change.
	 *
	 * @param next the value
	 */
	public void show(int next) {
		value = next;
		setTooltip(tip.apply(next));
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		int x = getX();
		int y = getY();
		int lit = (int) Math.round(role.scale().fraction().applyAsDouble(value) * (DOTS.length - 1));
		for (int i = 0; i < DOTS.length; i++) {
			dot(graphics, x + DOTS[i][0], y + DOTS[i][1], i <= lit ? role.color() : dim(role.color()));
		}
		for (int row = 0; row < BODY.length; row++) {
			bodyRow(graphics, x + BODY_DX, y + BODY_DX + row, BODY[row]);
		}
		pointer(graphics, x + CENTRE, y + CENTRE, x + BODY_DX + TIPS[lit][0], y + BODY_DX + TIPS[lit][1]);
	}

	/** One row of the body, drawn in runs of one tone. */
	private static void bodyRow(GuiGraphicsExtractor graphics, int x, int y, String row) {
		int start = 0;
		for (int i = 1; i <= row.length(); i++) {
			if (i == row.length() || row.charAt(i) != row.charAt(start)) {
				run(graphics, x + start, x + i, y, row.charAt(start));
				start = i;
			}
		}
	}

	/** A run of one tone of the body; '.' is outside it. */
	private static void run(GuiGraphicsExtractor graphics, int from, int to, int y, char tone) {
		if (tone != '.') {
			graphics.fill(from, y, to, y + 1, tone == 'h' ? HIGH : tone == 'm' ? MID : DARK);
		}
	}

	/** A one-pixel line from the centre to the tip, a step at a time. */
	private static void pointer(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1) {
		int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
		for (int i = 0; i <= steps; i++) {
			double t = steps == 0 ? 0 : (double) i / steps;
			dot(graphics, (int) Math.round(x0 + (x1 - x0) * t), (int) Math.round(y0 + (y1 - y0) * t), POINTER);
		}
	}

	private static void dot(GuiGraphicsExtractor graphics, int x, int y, int color) {
		graphics.fill(x, y, x + 1, y + 1, color);
	}

	private static int dim(int color) {
		int r = (int) ((color >> 16 & 0xFF) * DIM);
		int g = (int) ((color >> 8 & 0xFF) * DIM);
		int b = (int) ((color & 0xFF) * DIM);
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
