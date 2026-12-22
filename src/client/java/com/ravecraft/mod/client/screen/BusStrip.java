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
import com.ravecraft.mod.core.mixer.TableStrip;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.BlockPos;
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
	private static final int DCA_FADER_X = 13;
	/** A DCA fader's height is its strip's less this. */
	private static final int DCA_FADER_LESS = 44;
	private static final int METER_X = 18;
	private static final int REV_HEAD_Y = 3;
	private static final int NOTCH_Y = 14;
	private static final int NOTCH_X = 6;
	private static final int NOTCH_W = MASTER_W - 2 * NOTCH_X;
	private static final int TYPE_Y = 25;
	private static final int RETURN_Y = 36;
	private static final MixerKnob.Role RETURN = new MixerKnob.Role(VoieStrip.VIOLET, DbStep.SCALE);
	private static final int MASTER_RULE_Y = 51;
	/** The room the reverb takes above the Master's name. */
	private static final int REVERB_H = 52;
	private static final int MASTER_NAME_Y = 3;
	private static final int MASTER_SIDES_Y = 13;
	private static final int MASTER_FADER_Y = 24;
	private static final int MASTER_FADER_X = 8;
	/** The Master fader's height is its place's less this. */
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
	 * @param aux the Aux, across the table
	 * @param at where the strip is
	 */
	static void addAux(Consumer<AbstractWidget> sink, MixerTable table, int aux, Place at) {
		AuxSettings now = table.aux(aux);
		int n = aux + 1;
		MixerToggle.Look pre = new MixerToggle.Look(MixerText.text("pre"), MixerText.text("post"), VoieStrip.COPPER,
				on -> MixerText.tip("pre_fader", new Object[] {n, MixerText.text(on ? "pre" : "post")}));
		sink.accept(new MixerToggle(at.x() + 2, at.y() + TOGGLE_Y, STRIP_W - 4, pre, now.preFader(),
				on -> table.setAux(aux, table.aux(aux).withPreFader(on))));
		sink.accept(fader(at, now.levelDb(), db -> MixerText.lines("aux", new Object[] {n, MixerText.db(db)}, n),
				db -> table.setAux(aux, table.aux(aux).withLevel(db))));
	}

	private static AmpFader fader(Place at, int db, IntFunction<Component> tip, IntConsumer set) {
		return new AmpFader(at.x() + FADER_X, at.y() + AUX_FADER_Y, at.h() - AUX_FADER_LESS, db, tip, set)
				.scaled(DbStep.SCALE).tipped();
	}

	/**
	 * Adds the fader of a Matrix strip.
	 *
	 * @param sink adds a widget to the screen
	 * @param table the table
	 * @param matrix the Matrix, across the table
	 * @param at where the strip is
	 */
	static void addMatrix(Consumer<AbstractWidget> sink, MixerTable table, int matrix, Place at) {
		int n = matrix + 1;
		sink.accept(fader(at, table.matrix(matrix).levelDb(),
				db -> MixerText.lines("matrix", new Object[] {n, MixerText.db(db)}, n),
				db -> table.setMatrix(matrix, table.matrix(matrix).withLevel(db))));
	}

	/**
	 * Adds the fader of a DCA strip.
	 *
	 * @param sink adds a widget to the screen
	 * @param table the table
	 * @param dca the DCA, from 0
	 * @param at where the strip is
	 */
	static void addDca(Consumer<AbstractWidget> sink, MixerTable table, int dca, Place at) {
		sink.accept(lone(at, table.master().dcaDb().get(dca),
				db -> MixerText.lines("dca", new Object[] {dca + 1, MixerText.db(db)}),
				db -> table.setMaster(table.master().withDca(dca, db))));
	}

	/** The fader of a strip that has no meter, in its middle. */
	static AmpFader lone(Place at, int db, IntFunction<Component> tip, IntConsumer set) {
		return new AmpFader(at.x() + DCA_FADER_X, at.y() + AUX_FADER_Y, at.h() - DCA_FADER_LESS, db, tip, set)
				.scaled(DbStep.SCALE).tipped();
	}

	/**
	 * Adds the reverb's type and return, at the top of a Master strip.
	 *
	 * @param sink adds a widget to the screen
	 * @param table the table
	 * @param x the strip's left edge
	 * @param y the strip's top
	 */
	static void addReverb(Consumer<AbstractWidget> sink, MixerTable table, int x, int y) {
		sink.accept(reverbType(x + NOTCH_X, y + NOTCH_Y, table.master().reverb(),
				type -> table.setMaster(table.master().withReverb(type))));
		sink.accept(reverbReturn(table, x + (MASTER_W - MixerKnob.SIZE) / 2, y + RETURN_Y));
	}

	/** The slider of a reverb's type. */
	private static MixerNotch reverbType(int x, int y, ReverbType now, Consumer<ReverbType> set) {
		MixerNotch.Look reverb = new MixerNotch.Look(ReverbType.values().length, VoieStrip.VIOLET,
				step -> MixerText.tip("reverb", new Object[] {reverbName(ReverbType.byIndex(step))}));
		return new MixerNotch(x, y, NOTCH_W, reverb, now.ordinal(), step -> set.accept(ReverbType.byIndex(step)));
	}

	/** The knob of the table's reverb return. */
	private static MixerKnob reverbReturn(MixerTable table, int x, int y) {
		return new MixerKnob(x, y, RETURN, table.master().returnDb(),
				db -> MixerText.tip("return", new Object[] {MixerText.db(db)}),
				db -> table.setMaster(table.master().withReturn(db)));
	}

	/** What is left of a Master strip under the reverb. */
	static Place underReverb(Place strip) {
		return new Place(strip.x(), strip.y() + REVERB_H, strip.h() - REVERB_H);
	}

	/**
	 * Adds the Master fader.
	 *
	 * @param sink adds a widget to the screen
	 * @param table the table
	 * @param at where the Master's name, fader and meters go
	 */
	static void addMaster(Consumer<AbstractWidget> sink, MixerTable table, Place at) {
		sink.accept(new AmpFader(at.x() + MASTER_FADER_X, at.y() + MASTER_FADER_Y, at.h() - MASTER_FADER_LESS,
				table.master().levelDb(), db -> MixerText.lines("master", new Object[] {MixerText.db(db)}),
				db -> table.setMaster(table.master().withLevel(db))).scaled(DbStep.SCALE).tipped());
	}

	/**
	 * Draws an Aux strip: its panel, number, meter and level.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param table the table
	 * @param meters the meters
	 * @param aux the Aux, across the table
	 * @param at where the strip is
	 */
	static void aux(GuiGraphicsExtractor graphics, Font font, MixerTable table, MixerMeters meters, int aux, Place at) {
		TableStrip strip = new TableStrip(TableStrip.Kind.AUX, aux);
		output(graphics, at, meters.peak(table.block(strip), MixerMeters.aux(table.slot(strip))));
		words(graphics, font, strip, table.aux(aux).levelDb(), at);
	}

	/**
	 * Draws a Matrix strip: its panel, number, level, and the meter of the louder of its two sides.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param table the table
	 * @param meters the meters
	 * @param matrix the Matrix, across the table
	 * @param at where the strip is
	 */
	static void matrix(GuiGraphicsExtractor graphics, Font font, MixerTable table, MixerMeters meters, int matrix,
			Place at) {
		TableStrip strip = new TableStrip(TableStrip.Kind.MATRIX, matrix);
		BlockPos block = table.block(strip);
		int slot = table.slot(strip);
		output(graphics, at, Math.max(meters.peak(block, MixerMeters.matrix(slot, 0)),
				meters.peak(block, MixerMeters.matrix(slot, 1))));
		words(graphics, font, strip, table.matrix(matrix).levelDb(), at);
	}

	/**
	 * Draws a DCA strip: its panel, name and level. No sound goes through it, so it has no meter.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param table the table
	 * @param dca the DCA, from 0
	 * @param at where the strip is
	 */
	static void dca(GuiGraphicsExtractor graphics, Font font, MixerTable table, int dca, Place at) {
		AmpPanel.recessed(graphics, at.x(), at.y(), STRIP_W, at.h());
		words(graphics, font, new TableStrip(TableStrip.Kind.DCA, dca), table.master().dcaDb().get(dca), at);
	}

	private static void output(GuiGraphicsExtractor graphics, Place at, float peak) {
		AmpPanel.recessed(graphics, at.x(), at.y(), STRIP_W, at.h());
		int fader = at.h() - AUX_FADER_LESS;
		AmpPanel.meter(graphics, at.x() + METER_X, at.y() + AUX_FADER_Y + fader, fader / PITCH,
				MeterScale.lit(peak, fader / PITCH));
	}

	private static void words(GuiGraphicsExtractor graphics, Font font, TableStrip strip, int db, Place at) {
		String name = MixerText.text("short." + strip.kind().name().toLowerCase(Locale.ROOT), strip.index() + 1)
				.getString();
		VoieStrip.centred(graphics, font, name, at.x(), at.y() + 3, MixerText.color(strip.kind()));
		VoieStrip.centred(graphics, font, MixerText.shortDb(db), at.x(), at.y() + at.h() - 11, TEXT);
	}

	/** Draws the panel of a Master strip. */
	static void masterPanel(GuiGraphicsExtractor graphics, Place at) {
		AmpPanel.recessed(graphics, at.x(), at.y(), MASTER_W, at.h());
	}

	/**
	 * Draws the reverb's labels at the top of a Master strip, and the line under it.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param table the table
	 * @param x the strip's left edge
	 * @param y the strip's top
	 */
	static void reverb(GuiGraphicsExtractor graphics, Font font, MixerTable table, int x, int y) {
		masterCentred(graphics, font, MixerText.text("label.reverb_short").getString(), x, y + REV_HEAD_Y,
				VoieStrip.VIOLET);
		masterCentred(graphics, font, reverbName(table.master().reverb()).getString(), x, y + TYPE_Y, VoieStrip.VIOLET);
		graphics.fill(x + 3, y + MASTER_RULE_Y, x + MASTER_W - 3, y + MASTER_RULE_Y + 1, RULE);
	}

	/**
	 * Draws the Master's name, meters and level.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param table the table
	 * @param meters the meters
	 * @param at where they go
	 */
	static void master(GuiGraphicsExtractor graphics, Font font, MixerTable table, MixerMeters meters, Place at) {
		int x = at.x();
		int y = at.y();
		masterCentred(graphics, font, MixerText.title(TableStrip.MASTER).getString(), x, y + MASTER_NAME_Y, TEXT);
		AmpPanel.side(graphics, font, MixerText.text("l"), x + LEFT_METER_X, y + MASTER_SIDES_Y, true);
		AmpPanel.side(graphics, font, MixerText.text("r"), x + RIGHT_METER_X, y + MASTER_SIDES_Y, false);
		int fader = at.h() - MASTER_FADER_LESS;
		int segments = fader / PITCH;
		int bottom = y + MASTER_FADER_Y + fader;
		AmpPanel.meter(graphics, x + LEFT_METER_X, bottom, segments,
				MeterScale.lit(meters.peak(table.block(TableStrip.MASTER), MixerMeters.MASTER_L), segments));
		AmpPanel.meter(graphics, x + RIGHT_METER_X, bottom, segments,
				MeterScale.lit(meters.peak(table.block(TableStrip.MASTER), MixerMeters.MASTER_R), segments));
		masterCentred(graphics, font, MixerText.shortDb(table.master().levelDb()), x, y + at.h() - 11, TEXT);
	}

	/** The name of a reverb type. */
	static Component reverbName(ReverbType type) {
		return MixerText.text("reverb." + type.id());
	}

	private static void masterCentred(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
		graphics.text(font, text, x + (MASTER_W - font.width(text) + 1) / 2, y, color, false);
	}
}
