package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.AmpPanel;
import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.mixer.MeterScale;
import com.ravecraft.mod.core.processor.ProcessorOutput;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/**
 * What a processor strip draws around its controls: its title in its group's colour, the letters and wires of its
 * input sockets, the value beside each knob, the limiter's light and the level meter of what the output sends.
 */
final class ProcessorStripView {
	private static final int TITLE_Y = 4;
	private static final int LETTER_A_X = 13;
	private static final int LETTER_B_X = 50;
	private static final int LETTER_DY = 2;
	private static final int WIRE_DOWN = 3;
	private static final int WIRE_IN = 4;
	private static final int VALUE_X = 18;
	private static final int VALUE_DY = 3;
	private static final int LED_X = 53;
	private static final int LED = 5;
	private static final int LED_DY = 4;
	private static final int METER_X = 60;
	private static final int SEGMENTS = 20;
	/** A reduction under this many decibels leaves the limiter's light off. */
	private static final double ACTING_DB = 0.1;
	private static final int LABEL = 0xFFD0D0D0;

	/**
	 * What the strip shows of the sound now.
	 *
	 * @param color its group's colour on the curve
	 * @param level the peak it sends, falling each tick
	 * @param reductionDb how far its limiter turns it down
	 */
	record Sound(int color, float level, double reductionDb) {
	}

	private ProcessorStripView() {
	}

	/**
	 * Draws a strip.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param at the strip's left edge and top
	 * @param index the output, from 0
	 * @param output its settings
	 * @param sound its level and its limiter
	 */
	static void draw(GuiGraphicsExtractor graphics, Font font, int[] at, int index, ProcessorOutput output,
			Sound sound) {
		int x = at[0];
		int y = at[1];
		Component title = ProcessorText.text("output", index + 1);
		graphics.text(font, title, x + (ProcessorStrip.W - font.width(title)) / 2, y + TITLE_Y, sound.color(), false);
		int letterY = y + ProcessorStrip.JACK_Y + ProcessorJack.HEIGHT - ProcessorJack.SIZE - LETTER_DY + 1;
		graphics.text(font, ProcessorText.text("input.a"), x + LETTER_A_X - font.width(ProcessorText.text("input.a")),
				letterY, LABEL, false);
		graphics.text(font, ProcessorText.text("input.b"), x + LETTER_B_X, letterY, LABEL, false);
		wires(graphics, x, y, output);
		for (int knob = 0; knob < ProcessorStrip.KNOBS; knob++) {
			graphics.text(font, ProcessorStrip.value(output, knob), x + VALUE_X,
					y + ProcessorStrip.KNOB_Y + knob * ProcessorStrip.KNOB_PITCH + VALUE_DY, SpeakerSprites.TEXT, false);
		}
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
				sound.reductionDb() > ACTING_DB ? SpeakerSprites.LED_ON : SpeakerSprites.LED_OFF, x + LED_X, ledY(y),
				LED, LED);
		AmpPanel.meter(graphics, x + METER_X, meterBottom(y), SEGMENTS, MeterScale.lit(sound.level(), SEGMENTS));
	}

	/**
	 * The reduction of the limiter, when the mouse is on its light.
	 *
	 * @param at the strip's left edge and top
	 * @param mouseX the mouse's column
	 * @param mouseY the mouse's row
	 * @param reductionDb how far the limiter turns the output down
	 * @return the tooltip's lines, none when the mouse is elsewhere
	 */
	static List<Component> ledTooltip(int[] at, int mouseX, int mouseY, double reductionDb) {
		int x = at[0] + LED_X;
		int y = ledY(at[1]);
		if (mouseX < x - 1 || mouseX > x + LED || mouseY < y - 1 || mouseY > y + LED) {
			return List.of();
		}
		String db = String.format(Locale.ROOT, "%.1f", reductionDb).replace('.', ProcessorText.decimal());
		return List.of(ProcessorText.text("reduction", db));
	}

	/** Each socket's wire in its colour while taken, grey while dropped, meeting in copper above the knobs. */
	private static void wires(GuiGraphicsExtractor graphics, int x, int y, ProcessorOutput output) {
		int top = y + ProcessorStrip.JACK_Y + ProcessorJack.HEIGHT;
		int join = top + WIRE_DOWN;
		int centre = x + ProcessorStrip.W / 2;
		int a = x + ProcessorStrip.JACK_A_X + ProcessorJack.SIZE / 2;
		int b = x + ProcessorStrip.JACK_B_X + ProcessorJack.SIZE / 2;
		int colorA = ProcessorJack.wire(0, output.source().takes(0));
		int colorB = ProcessorJack.wire(1, output.source().takes(1));
		graphics.fill(a, top, a + 1, join + 1, colorA);
		graphics.fill(a, join, centre, join + 1, colorA);
		graphics.fill(b, top, b + 1, join + 1, colorB);
		graphics.fill(centre + 1, join, b + 1, join + 1, colorB);
		graphics.fill(centre, join, centre + 1, join + WIRE_IN, SpeakerSprites.COPPER);
		graphics.fill(centre - 1, join + WIRE_IN, centre + 2, join + WIRE_IN + 1, SpeakerSprites.COPPER);
	}

	private static int ledY(int y) {
		return y + ProcessorStrip.KNOB_Y + (ProcessorStrip.KNOBS - 1) * ProcessorStrip.KNOB_PITCH + LED_DY;
	}

	private static int meterBottom(int y) {
		return y + ProcessorStrip.KNOB_Y + ProcessorStrip.KNOBS * ProcessorStrip.KNOB_PITCH - 1;
	}
}
