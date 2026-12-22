package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.core.audio.mix.EffectTail;
import com.ravecraft.mod.core.mixer.EffectKind;
import com.ravecraft.mod.core.mixer.EffectSettings;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** What an effect does to a single hit, over a fixed time: the hit in white, then its echoes or its tail. */
final class TailPane {
	private static final int INSET = 6;
	private static final int W = DigitalLayout.GLASS_W - 2 * INSET;
	private static final int BOTTOM = DigitalLayout.GLASS_H - 8;
	private static final int H = 49;
	private static final int BAR_W = 3;
	/** Echoes closer than this are drawn thinner, to stay apart. */
	private static final int CLOSE_MS = 40;
	private static final double MS = 1_000;
	private static final int TIME_Y = 4;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int TIME = 0xFF82828C;

	private TailPane() {
	}

	/** Draws the pane of an effect with its corner at (x, y). */
	static void draw(GuiGraphicsExtractor graphics, Font font, EffectSettings effect, int x, int y) {
		CurvePane.glass(graphics, x, y, DigitalLayout.GLASS_W, DigitalLayout.GLASS_H);
		boolean reverb = effect.kind() == EffectKind.REVERB;
		if (reverb) {
			tail(graphics, effect, x + INSET, y + BOTTOM);
		} else {
			echoes(graphics, effect, x + INSET, y + BOTTOM);
		}
		column(graphics, x + INSET, y + BOTTOM, BAR_W, 1, WHITE);
		String time = MixerText.text("label.seconds", (int) (reverb ? EffectTail.REVERB_SECONDS : EffectTail.DELAY_SECONDS))
				.getString();
		graphics.text(font, time, x + DigitalLayout.GLASS_W - INSET - font.width(time), y + TIME_Y, TIME, false);
	}

	private static void tail(GuiGraphicsExtractor graphics, EffectSettings effect, int x, int bottom) {
		for (int i = 0; i < W; i++) {
			double height = EffectTail.reverb(effect.reverb(), EffectTail.REVERB_SECONDS * i / W);
			column(graphics, x + i, bottom, 1, height, VoieStrip.VIOLET);
		}
	}

	private static void echoes(GuiGraphicsExtractor graphics, EffectSettings effect, int x, int bottom) {
		int w = effect.timeMs() < CLOSE_MS ? BAR_W - 1 : BAR_W;
		for (int n = 1; n <= EffectTail.echoes(effect.timeMs()); n++) {
			int left = x + (int) Math.round(n * effect.timeMs() / MS / EffectTail.DELAY_SECONDS * W);
			column(graphics, left, bottom, w, EffectTail.echo(effect.repeats(), n), VoieStrip.VIOLET);
		}
	}

	/** A bar as high as a sound is loud, from 0 to 1. */
	private static void column(GuiGraphicsExtractor graphics, int x, int bottom, int w, double height, int color) {
		graphics.fill(x, bottom - (int) Math.round(height * H), x + w, bottom, color);
	}
}
