package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.core.cable.network.NetworkPalette;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/**
 * One of the two input sockets drawn at the top of a processor strip, as the charter marks them: an orange dot above
 * input A (left), a blue one above input B (right). Lit in its colour while the output takes it; a click takes it or
 * drops it.
 */
final class ProcessorJack extends AbstractButton {
	/** The width of a socket. */
	static final int SIZE = 7;
	/** The height of a socket with its dot above. */
	static final int HEIGHT = SIZE + 3;
	private static final int DOT_W = 3;
	private static final int DOT_H = 2;
	private static final int OFF = 0xFF6E6E6E;
	private static final int HOLE = 0xFF141414;
	private static final int HOVER = 0x60FFFFFF;

	private final int input;
	private final BooleanSupplier taken;
	private final Runnable onPress;

	/**
	 * A socket.
	 *
	 * @param x the left edge
	 * @param y the top of its dot
	 * @param input 0 for A, 1 for B
	 * @param taken whether the output takes it now
	 * @param look its tooltip
	 * @param onPress what a click does
	 */
	ProcessorJack(int x, int y, int input, BooleanSupplier taken, Tooltip look, Runnable onPress) {
		super(x, y, SIZE, HEIGHT, Component.translatable("screen.ravecraft.sockets.socket.processor." + input));
		this.input = input;
		this.taken = taken;
		this.onPress = onPress;
		setTooltip(look);
	}

	/**
	 * The colour of an input: orange for A, blue for B.
	 *
	 * @param input 0 for A, 1 for B
	 * @return the colour
	 */
	static int color(int input) {
		return input == 0 ? NetworkPalette.ORANGE : NetworkPalette.BLUE;
	}

	/**
	 * The colour of an input's wire.
	 *
	 * @param input 0 for A, 1 for B
	 * @param taken whether the output takes it
	 * @return its colour, or grey when dropped
	 */
	static int wire(int input, boolean taken) {
		return taken ? color(input) : OFF;
	}

	@Override
	public void onPress(InputWithModifiers press) {
		onPress.run();
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		int x = getX();
		int y = getY();
		graphics.fill(x + (SIZE - DOT_W) / 2, y, x + (SIZE + DOT_W) / 2, y + DOT_H, color(input));
		int top = y + HEIGHT - SIZE;
		graphics.fill(x, top, x + SIZE, top + SIZE, wire(input, taken.getAsBoolean()));
		graphics.fill(x + 2, top + 2, x + SIZE - 2, top + SIZE - 2, HOLE);
		if (isHovered()) {
			graphics.fill(x, top, x + SIZE, top + 1, HOVER);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
