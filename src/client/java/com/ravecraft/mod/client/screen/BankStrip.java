package com.ravecraft.mod.client.screen;

import static com.ravecraft.mod.client.screen.MixerLayout.STRIP_W;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.client.audio.render.PflSelection;
import com.ravecraft.mod.client.screen.widget.AmpPanel;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

/**
 * A voie's strip in the digital mixer's window: its number and signal LED, mute and PFL, its fader and its meter. The
 * rest of the voie is on the pages. The Aux and the Master use the strips of {@link BusStrip}, as on the analog mixer.
 */
final class BankStrip {
	private static final int BUTTONS_Y = 14;
	private static final int FADER_Y = 30;
	/** The fader's height is the strip's less this. */
	private static final int FADER_LESS = FADER_Y + 14;
	private static final int VALUE_UP = 11;
	private static final int FRAME = 0xFFFFFFFF;

	private BankStrip() {
	}

	/**
	 * Adds the controls of a voie's strip.
	 *
	 * @param sink adds a widget to the screen
	 * @param table the table
	 * @param pfl the voies listened to in the headphones
	 * @param voie the voie, across the table
	 * @param at where the strip is
	 */
	static void add(Consumer<AbstractWidget> sink, MixerTable table, PflSelection pfl, int voie, Place at) {
		VoieStrip.buttons(sink, table, voie, at.x(), at.y() + BUTTONS_Y, pfl);
		sink.accept(VoieStrip.fader(table, voie, fader(at)));
	}

	private static Place fader(Place at) {
		return new Place(at.x(), at.y() + FADER_Y, at.h() - FADER_LESS);
	}

	/**
	 * Draws a voie's strip: its panel, number, LED, meter and level.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param table the table
	 * @param meters the meters
	 * @param voie the voie, across the table
	 * @param at where the strip is
	 */
	static void draw(GuiGraphicsExtractor graphics, Font font, MixerTable table, MixerMeters meters, int voie,
			Place at) {
		AmpPanel.recessed(graphics, at.x(), at.y(), STRIP_W, at.h());
		float peak = meters.peak(table.voieBlock(voie), table.voieSlot(voie));
		VoieStrip.head(graphics, font, voie, peak, at.x(), at.y());
		VoieStrip.meter(graphics, peak, fader(at));
		VoieStrip.level(graphics, font, table.voie(voie), at.x(), at.y() + at.h() - VALUE_UP);
	}

	/**
	 * Frames the chosen strip.
	 *
	 * @param graphics where to draw
	 * @param at where the strip is
	 * @param w its width
	 */
	static void frame(GuiGraphicsExtractor graphics, Place at, int w) {
		int right = at.x() + w;
		int bottom = at.y() + at.h();
		graphics.fill(at.x(), at.y(), right, at.y() + 1, FRAME);
		graphics.fill(at.x(), bottom - 1, right, bottom, FRAME);
		graphics.fill(at.x(), at.y(), at.x() + 1, bottom, FRAME);
		graphics.fill(right - 1, at.y(), right, bottom, FRAME);
	}
}
