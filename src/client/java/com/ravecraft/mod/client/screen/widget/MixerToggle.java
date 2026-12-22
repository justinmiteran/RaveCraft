package com.ravecraft.mod.client.screen.widget;

import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/**
 * A small mixer button that stays in or out: a vanilla button, filled with its colour while in. Its tooltip names it
 * and says what it does.
 */
public final class MixerToggle extends AbstractButton {
	/** The button's height. */
	public static final int HEIGHT = 12;
	private static final int TEXT_H = 8;
	private static final int TEXT = 0xFFFFFFFF;
	private static final int IDLE = 0xFFA0A0A0;

	private final Look look;
	private final Consumer<Boolean> onChange;
	private boolean on;

	/**
	 * How a toggle shows.
	 *
	 * @param in its label while in
	 * @param out its label while out
	 * @param color its fill while in
	 * @param tip its tooltip in each state
	 */
	public record Look(Component in, Component out, int color, Function<Boolean, Tooltip> tip) {
	}

	/**
	 * A toggle in {@code on}.
	 *
	 * @param x the left edge
	 * @param y the top
	 * @param width the width
	 * @param look its labels, colour and tooltip
	 * @param on whether it starts in
	 * @param onChange gets each new state
	 */
	public MixerToggle(int x, int y, int width, Look look, boolean on, Consumer<Boolean> onChange) {
		super(x, y, width, HEIGHT, look.out());
		this.look = look;
		this.onChange = onChange;
		this.on = on;
		show();
	}

	@Override
	public void onPress(InputWithModifiers input) {
		on = !on;
		show();
		onChange.accept(on);
	}

	/**
	 * Shows a state set elsewhere, without reporting it.
	 *
	 * @param next the state
	 */
	public void show(boolean next) {
		on = next;
		show();
	}

	private void show() {
		setMessage(on ? look.in() : look.out());
		setTooltip(look.tip().apply(on));
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		extractDefaultSprite(graphics);
		if (on) {
			graphics.fill(getX() + 1, getY() + 1, getRight() - 1, getBottom() - 1, look.color());
		}
		Font font = Minecraft.getInstance().font;
		Component text = getMessage();
		graphics.text(font, text, getX() + (width - font.width(text) + 1) / 2, getY() + (height - TEXT_H) / 2,
				active ? TEXT : IDLE, true);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
