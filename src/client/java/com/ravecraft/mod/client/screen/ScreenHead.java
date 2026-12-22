package com.ravecraft.mod.client.screen;

import static com.ravecraft.mod.client.screen.DigitalLayout.NAME_X;
import static com.ravecraft.mod.client.screen.DigitalLayout.NAME_Y;
import static com.ravecraft.mod.client.screen.DigitalLayout.TABS_X;
import static com.ravecraft.mod.client.screen.DigitalLayout.TABS_Y;

import com.ravecraft.mod.client.screen.widget.FoldArrow;
import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.client.screen.widget.TextTab;
import com.ravecraft.mod.core.mixer.EffectKind;
import com.ravecraft.mod.core.mixer.TableStrip;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/** The top line of the digital mixer's screen: the chosen strip's name, the tabs of its pages, the arrow that folds. */
final class ScreenHead {
	/** Between two tabs. */
	static final int GAP = 2;
	private static final int NOTE = 0xFFD0D0D0;
	/** A note starts where a tab's word does. */
	private static final int NOTE_X = TABS_X + 6;

	private ScreenHead() {
	}

	/**
	 * Adds the arrow, then the tabs of the chosen strip's pages; none is lit while the screen is folded.
	 *
	 * @param sink adds a widget to the screen
	 * @param selection what the window shows
	 * @param x the screen's left edge
	 * @param y the screen's top
	 * @param rebuild makes the screen's controls again
	 */
	static void add(Consumer<AbstractWidget> sink, StripSelection selection, int x, int y, Runnable rebuild) {
		if (!selection.wholeTable()) {
			boolean folded = selection.folded();
			sink.accept(new FoldArrow(x + DigitalLayout.FOLD_X, y + DigitalLayout.FOLD_Y, folded,
					MixerText.text(folded ? "unfold" : "fold"), () -> {
						selection.fold(!folded);
						rebuild.run();
					}));
		}
		if (selection.paged()) {
			addTabs(sink, selection, x, y, rebuild);
		}
	}

	/** Adds a tab per page of the chosen strip, each with its tooltip. */
	private static void addTabs(Consumer<AbstractWidget> sink, StripSelection selection, int x, int y,
			Runnable rebuild) {
		int left = x + TABS_X;
		for (StripPage each : StripPage.of(selection.strip().kind())) {
			TextTab tab = new TextTab(left, y + TABS_Y, each.text(), VoieStrip.COPPER,
					!selection.folded() && each == selection.page(), () -> {
				selection.show(each);
				rebuild.run();
			});
			tab.setTooltip(each.tip());
			sink.accept(tab);
			left += tab.getWidth() + GAP;
		}
	}

	/**
	 * Draws the name, and what stands for the tabs where there are none.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param table the table
	 * @param selection what the window shows
	 * @param x the screen's left edge
	 * @param y the screen's top
	 */
	static void draw(GuiGraphicsExtractor graphics, Font font, MixerTable table, StripSelection selection, int x, int y) {
		if (selection.wholeTable()) {
			graphics.text(font, selection.title(), x + NAME_X, y + NAME_Y, VoieStrip.STEEL, false);
			return;
		}
		TableStrip strip = selection.strip();
		String name = SpeakerSprites.fit(font, MixerText.title(strip).getString(), TABS_X - NAME_X);
		graphics.text(font, name, x + NAME_X, y + NAME_Y, MixerText.color(strip.kind()), false);
		if (strip.kind() == TableStrip.Kind.DCA) {
			note(graphics, font, MixerText.text("label.dca_voies"), x, y);
		} else if (strip.kind() == TableStrip.Kind.EFFECT && selection.folded()) {
			boolean reverb = table.effect(strip.index()).kind() == EffectKind.REVERB;
			note(graphics, font, MixerText.text(reverb ? "label.reverb" : "label.delay"), x, y);
		}
	}

	private static void note(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y) {
		graphics.text(font, text, x + NOTE_X, y + NAME_Y, NOTE, false);
	}
}
