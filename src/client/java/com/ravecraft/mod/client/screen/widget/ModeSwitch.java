package com.ravecraft.mod.client.screen.widget;

import com.ravecraft.mod.core.controls.Wheel;
import com.ravecraft.mod.core.amp.AmpMode;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * An amplifier's mode as a three-position slide switch, like the one on the back of a real amplifier: a copper knob
 * stops over the first letter of each mode. A click or a drag picks the nearest stop; left and right step through them.
 */
public final class ModeSwitch extends AbstractWidget {
	/** The switch's width. */
	public static final int WIDTH = 60;
	/** The switch's height, letters included. */
	public static final int HEIGHT = 22;
	private static final AmpMode[] MODES = AmpMode.values();
	private static final int INSET = 6;
	private static final int KNOB = 11;
	private static final int SLOT_TOP = 3;
	private static final int SLOT_H = 5;
	private static final int TICK_Y = 10;
	private static final int LETTER_Y = 14;
	private static final int SLOT = 0xFF101012;
	private static final int SLOT_LIGHT = 0xFF28282C;
	private static final int TICK = 0xFF969696;
	private static final int FRAME = 0xFF000000;

	private final Function<AmpMode, Component> name;
	private final Function<AmpMode, Component> tooltip;
	private final Consumer<AmpMode> onChange;
	private AmpMode mode;

	/**
	 * A switch on {@code mode}.
	 *
	 * @param x the left edge
	 * @param y the top
	 * @param mode the mode shown first
	 * @param name a mode's name, whose first letter marks its stop
	 * @param tooltip a mode's tooltip
	 * @param onChange gets each new mode
	 */
	public ModeSwitch(int x, int y, AmpMode mode, Function<AmpMode, Component> name,
			Function<AmpMode, Component> tooltip, Consumer<AmpMode> onChange) {
		super(x, y, WIDTH, HEIGHT, Component.empty());
		this.mode = mode;
		this.name = name;
		this.tooltip = tooltip;
		this.onChange = onChange;
		updateLabel();
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		choose(MODES[nearest(event.x())]);
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dx, double dy) {
		choose(MODES[nearest(event.x())]);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isLeft() || event.isRight()) {
			int next = Mth.clamp(mode.ordinal() + (event.isRight() ? 1 : -1), 0, MODES.length - 1);
			choose(MODES[next]);
			return true;
		}
		return false;
	}

	/** The wheel moves the switch one position per notch, up to go right. */
	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (scrollY == 0) {
			return false;
		}
		choose(MODES[Mth.clamp(mode.ordinal() + Wheel.step(scrollY), 0, MODES.length - 1)]);
		return true;
	}

	private int nearest(double mouseX) {
		int stop = (int) Math.round((mouseX - getX() - INSET) / spacing());
		return Mth.clamp(stop, 0, MODES.length - 1);
	}

	private int spacing() {
		return (width - 2 * INSET) / (MODES.length - 1);
	}

	private int stopX(int stop) {
		return getX() + INSET + stop * spacing();
	}

	private void choose(AmpMode value) {
		if (value != mode) {
			mode = value;
			updateLabel();
			onChange.accept(value);
		}
	}

	private void updateLabel() {
		setMessage(name.apply(mode));
		setTooltip(Tooltip.create(tooltip.apply(mode)));
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		int x = getX();
		int y = getY();
		graphics.fill(x, y + SLOT_TOP, x + width, y + SLOT_TOP + SLOT_H, SLOT);
		graphics.fill(x + 1, y + SLOT_TOP + 1, x + width - 1, y + SLOT_TOP + 2, SLOT_LIGHT);
		Font font = Minecraft.getInstance().font;
		for (AmpMode stop : MODES) {
			int sx = stopX(stop.ordinal());
			graphics.fill(sx, y + TICK_Y, sx + 1, y + TICK_Y + 2, TICK);
			String letter = name.apply(stop).getString().substring(0, 1);
			graphics.text(font, letter, sx - font.width(letter) / 2 + 1, y + LETTER_Y,
					stop == mode ? SpeakerSprites.TEXT : SpeakerSprites.MUTED, true);
		}
		drawKnob(graphics, stopX(mode.ordinal()) - KNOB / 2, y);
	}

	/** The knob: a copper button in a black frame, lit from the top-left, with a groove down its middle. */
	private void drawKnob(GuiGraphicsExtractor graphics, int x, int y) {
		int right = x + KNOB;
		int bottom = y + KNOB;
		graphics.fill(x, y, right, bottom, FRAME);
		graphics.fill(x + 1, y + 1, right - 1, bottom - 1, SpeakerSprites.COPPER);
		graphics.fill(x + 1, y + 1, right - 1, y + 2, SpeakerSprites.COPPER_LIGHT);
		graphics.fill(x + 1, y + 1, x + 2, bottom - 1, SpeakerSprites.COPPER_LIGHT);
		graphics.fill(x + 1, bottom - 2, right - 1, bottom - 1, SpeakerSprites.COPPER_DARK);
		graphics.fill(right - 2, y + 1, right - 1, bottom - 1, SpeakerSprites.COPPER_DARK);
		int mid = x + KNOB / 2;
		graphics.fill(mid, y + 2, mid + 1, bottom - 2, SpeakerSprites.COPPER_DARK);
		if (isHoveredOrFocused()) {
			graphics.fill(x, y, right, y + 1, SpeakerSprites.TEXT);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
