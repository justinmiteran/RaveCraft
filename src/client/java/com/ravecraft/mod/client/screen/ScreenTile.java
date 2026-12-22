package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** A button of the digital mixer's screen: a tile of dark glass with two lines, edged in copper while on. */
final class ScreenTile extends AbstractButton {
	private static final int ON = 0xFF462C1A;
	private static final int EDGE = 0xFF3C3C44;
	private static final int EDGE_HOVERED = 0xFF82828C;
	/** What a text leaves free on each side. */
	private static final int MARGIN = 5;

	private final Look look;
	private final boolean on;
	private final Runnable press;

	/**
	 * What a tile says.
	 *
	 * @param head its first line
	 * @param headColor that line's colour
	 * @param headCentred whether it is centred, or starts at the left
	 * @param body its second line, centred
	 * @param bodyColor that line's colour
	 */
	record Look(Component head, int headColor, boolean headCentred, Component body, int bodyColor) {
	}

	/**
	 * A tile.
	 *
	 * @param at its place and size
	 * @param look what it says
	 * @param on whether it is lit
	 * @param tip its tooltip
	 * @param press what a press does
	 */
	ScreenTile(ScreenRectangle at, Look look, boolean on, Tooltip tip, Runnable press) {
		super(at.left(), at.top(), at.width(), at.height(), CommonComponents.joinForNarration(look.head(), look.body()));
		this.look = look;
		this.on = on;
		this.press = press;
		setTooltip(tip);
	}

	@Override
	public void onPress(InputWithModifiers input) {
		press.run();
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		int idle = isHoveredOrFocused() ? EDGE_HOVERED : EDGE;
		graphics.fill(getX(), getY(), getRight(), getBottom(), on ? VoieStrip.COPPER : idle);
		graphics.fill(getX() + 1, getY() + 1, getRight() - 1, getBottom() - 1, on ? ON : CurvePane.GLASS);
		line(graphics, look.head(), look.headColor(), look.headCentred(), getY() + height / 4 - 4);
		line(graphics, look.body(), look.bodyColor(), true, getY() + height * 2 / 3 - 4);
	}

	private void line(GuiGraphicsExtractor graphics, Component text, int color, boolean centred, int y) {
		Font font = Minecraft.getInstance().font;
		String fitted = SpeakerSprites.fit(font, text.getString(), width - 2 * MARGIN);
		int left = centred ? (width - font.width(fitted) + 1) / 2 : MARGIN;
		graphics.text(font, fitted, getX() + left, y, color, false);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
