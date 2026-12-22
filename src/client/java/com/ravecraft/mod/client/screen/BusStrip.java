package com.ravecraft.mod.client.screen;

import static com.ravecraft.mod.client.screen.MixerLayout.MASTER_W;
import static com.ravecraft.mod.client.screen.MixerLayout.STRIP_W;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.client.screen.widget.AmpFader;
import com.ravecraft.mod.client.screen.widget.AmpPanel;
import com.ravecraft.mod.client.screen.widget.MixerKnob;
import com.ravecraft.mod.client.screen.widget.MixerNotch;
import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.MeterScale;
import com.ravecraft.mod.core.mixer.ReverbType;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/**
 * The output strips of the mixer screen. An Aux strip is half a voie's height: its number, Pre or Post, its fader and
 * its meter. The Master strip holds at its top the table's reverb, its type and return, then the Master fader and
 * the left and right meters.
 */
final class BusStrip {
	private static final int TEXT = 0xFFFFFFFF;
	private static final int RULE = 0xFF46464C;
	private static final int TOGGLE_Y = 14;
	private static final int AUX_FADER_Y = 30;
	/** An Aux fader's height is its strip's less this. */
	private static final int AUX_FADER_LESS = 42;
	private static final int FADER_X = 6;
	private static final int METER_X = 18;
	private static final int REV_HEAD_Y = 3;
	private static final int NOTCH_Y = 14;
	private static final int NOTCH_X = 6;
	private static final int TYPE_Y = 25;
	private static final int RETURN_Y = 36;
	private static final MixerKnob.Role RETURN = new MixerKnob.Role(VoieStrip.VIOLET, DbStep.SCALE);
	private static final int MASTER_RULE_Y = 51;
	private static final int MASTER_NAME_Y = 55;
	private static final int MASTER_SIDES_Y = 65;
	private static final int MASTER_FADER_Y = 76;
	private static final int MASTER_FADER_X = 8;
	/** The Master fader's height is the strip's less this. */
	private static final int MASTER_FADER_LESS = MASTER_FADER_Y + 13;
	private static final int LEFT_METER_X = 22;
	private static final int RIGHT_METER_X = 31;
	private static final int PITCH = 3;

	private BusStrip() {
	}

	/**
	 * Adds the controls of an Aux strip.
	 *
	 * @param sink adds a widget to the screen
	 * @param table the table
	 * @param layout the screen's layout
	 * @param aux the Aux, across the table
	 * @param x the strip's left edge
	 * @param y the strip's top
	 */
	static void addAux(Consumer<AbstractWidget> sink, MixerTable table, MixerLayout layout, int aux, int x, int y) {
		AuxSettings now = table.aux(aux);
		int n = aux + 1;
		MixerToggle.Look pre = new MixerToggle.Look(MixerText.text("pre"), MixerText.text("post"), VoieStrip.COPPER,
				on -> MixerText.tip("pre_fader", new Object[] {n, MixerText.text(on ? "pre" : "post")}));
		sink.accept(new MixerToggle(x + 2, y + TOGGLE_Y, STRIP_W - 4, pre, now.preFader(),
				on -> table.setAux(aux, new AuxSettings(table.aux(aux).levelDb(), on))));
		sink.accept(new AmpFader(x + FADER_X, y + AUX_FADER_Y, layout.half() - AUX_FADER_LESS, now.levelDb(),
				db -> MixerText.lines("aux", new Object[] {n, MixerText.db(db)}, n),
				db -> table.setAux(aux, new AuxSettings(db, table.aux(aux).preFader()))).scaled(DbStep.SCALE)
				.tipped());
	}

	/**
	 * Adds the reverb's type and return, and the Master fader.
	 *
	 * @param sink adds a widget to the screen
	 * @param table the table
	 * @param layout the screen's layout
	 * @param x the strip's left edge
	 * @param y the strip's top
	 */
	static void addMaster(Consumer<AbstractWidget> sink, MixerTable table, MixerLayout layout, int x, int y) {
		MixerNotch.Look reverb = new MixerNotch.Look(ReverbType.values().length, VoieStrip.VIOLET,
				step -> MixerText.tip("reverb", new Object[] {reverbName(ReverbType.byIndex(step))}));
		sink.accept(new MixerNotch(x + NOTCH_X, y + NOTCH_Y, MASTER_W - 2 * NOTCH_X, reverb,
				table.master().reverb().ordinal(),
				step -> table.setMaster(table.master().withReverb(ReverbType.byIndex(step)))));
		sink.accept(new MixerKnob(x + (MASTER_W - MixerKnob.SIZE) / 2, y + RETURN_Y, RETURN, table.master().returnDb(),
				db -> MixerText.tip("return", new Object[] {MixerText.db(db)}),
				db -> table.setMaster(table.master().withReturn(db))));
		sink.accept(new AmpFader(x + MASTER_FADER_X, y + MASTER_FADER_Y, layout.height() - MASTER_FADER_LESS,
				table.master().levelDb(), db -> MixerText.lines("master", new Object[] {MixerText.db(db)}),
				db -> table.setMaster(table.master().withLevel(db))).scaled(DbStep.SCALE).tipped());
	}

	/**
	 * Draws an Aux strip: its panel, number, meter and level.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param view the table, its layout and its meters
	 * @param aux the Aux, across the table
	 * @param x the strip's left edge
	 * @param y the strip's top
	 */
	static void aux(GuiGraphicsExtractor graphics, Font font, MixerScreen.View view, int aux, int x, int y) {
		MixerTable table = view.table();
		int half = view.layout().half();
		AmpPanel.recessed(graphics, x, y, STRIP_W, half);
		VoieStrip.centred(graphics, font, "Aux " + (aux + 1), x, y + 3, VoieStrip.GREEN);
		int fader = half - AUX_FADER_LESS;
		float peak = view.meters().peak(table.auxBlock(aux), MixerMeters.aux(table.auxSlot(aux)));
		AmpPanel.meter(graphics, x + METER_X, y + AUX_FADER_Y + fader, fader / PITCH,
				MeterScale.lit(peak, fader / PITCH));
		VoieStrip.centred(graphics, font, MixerText.shortDb(table.aux(aux).levelDb()), x, y + half - 11, TEXT);
	}

	/**
	 * Draws the Master strip: its panel, name, meters and level.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param view the table, its layout and its meters
	 * @param x the strip's left edge
	 * @param y the strip's top
	 */
	static void master(GuiGraphicsExtractor graphics, Font font, MixerScreen.View view, int x, int y) {
		MixerTable table = view.table();
		int height = view.layout().height();
		AmpPanel.recessed(graphics, x, y, MASTER_W, height);
		masterCentred(graphics, font, "Rev", x, y + REV_HEAD_Y, VoieStrip.VIOLET);
		masterCentred(graphics, font, reverbName(table.master().reverb()).getString(), x, y + TYPE_Y, VoieStrip.VIOLET);
		graphics.fill(x + 3, y + MASTER_RULE_Y, x + MASTER_W - 3, y + MASTER_RULE_Y + 1, RULE);
		String name = "Master";
		graphics.text(font, name, x + (MASTER_W - font.width(name) + 1) / 2, y + MASTER_NAME_Y, TEXT, false);
		graphics.text(font, MixerText.text("l"), x + LEFT_METER_X, y + MASTER_SIDES_Y, VoieStrip.COPPER, false);
		graphics.text(font, MixerText.text("r"), x + RIGHT_METER_X, y + MASTER_SIDES_Y, VoieStrip.BLUE, false);
		int fader = height - MASTER_FADER_LESS;
		int segments = fader / PITCH;
		int bottom = y + MASTER_FADER_Y + fader;
		MixerMeters meters = view.meters();
		AmpPanel.meter(graphics, x + LEFT_METER_X, bottom, segments,
				MeterScale.lit(meters.peak(table.masterBlock(), MixerMeters.MASTER_L), segments));
		AmpPanel.meter(graphics, x + RIGHT_METER_X, bottom, segments,
				MeterScale.lit(meters.peak(table.masterBlock(), MixerMeters.MASTER_R), segments));
		String db = MixerText.shortDb(table.master().levelDb()) + " dB";
		graphics.text(font, db, x + (MASTER_W - font.width(db) + 1) / 2, y + height - 11, TEXT, false);
	}

	private static Component reverbName(ReverbType type) {
		return MixerText.text("reverb." + type.id());
	}

	private static void masterCentred(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
		graphics.text(font, text, x + (MASTER_W - font.width(text) + 1) / 2, y, color, false);
	}
}
