package com.ravecraft.mod.client.screen;

import static com.ravecraft.mod.client.screen.MixerLayout.STRIP_W;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.client.audio.render.PflSelection;
import com.ravecraft.mod.client.screen.widget.AmpFader;
import com.ravecraft.mod.client.screen.widget.AmpPanel;
import com.ravecraft.mod.client.screen.widget.MixerKnob;
import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.audio.mix.PflEntries;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.controls.SliderScale;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.MeterScale;
import com.ravecraft.mod.core.mixer.TableStrip;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * A voie strip of the mixer screen, top to bottom: its number and signal LED, gain, 80 Hz low cut, treble, mid and
 * bass, the Aux sends in a grid two wide, the reverb send, balance, mute and PFL, then the fader and its meter.
 */
final class VoieStrip {
	static final int COPPER = SpeakerSprites.COPPER;
	/** The EQ's colour, and only the EQ's: the right side takes the channel blue. */
	static final int BLUE = 0xFF508CE6;
	static final int GREEN = 0xFF50BE50;
	static final int TURQUOISE = 0xFF46BEBE;
	static final int VIOLET = 0xFFA064DC;
	private static final int AMBER = 0xFFE6B43C;
	static final int STEEL = 0xFFAFAFB6;
	static final int RED = 0xFFC83C30;
	static final int RULE = 0xFF46464C;
	private static final int TEXT = 0xFFFFFFFF;
	private static final int KNOB_X = (STRIP_W - MixerKnob.SIZE) / 2;
	private static final int SEND_X = 2;
	private static final int SEND_PITCH = 15;
	private static final int MUTE_W = 13;
	private static final int FADER_X = 6;
	private static final int METER_X = 18;
	private static final int SEGMENT = 3;
	private static final int LED = 5;
	private static final float SIGNAL = 0.001f;

	private static final Control GAIN = new Control("gain",
			new MixerKnob.Role(COPPER, SliderScale.steps(-VoieSettings.MAX_GAIN, VoieSettings.MAX_GAIN)),
			MixerText::db, VoieSettings::withGain);
	private static final MixerKnob.Role EQ_ROLE = new MixerKnob.Role(BLUE,
			SliderScale.steps(-VoieSettings.MAX_EQ, VoieSettings.MAX_EQ));
	private static final Control HIGH = new Control("high", EQ_ROLE, MixerText::db, VoieSettings::withHigh);
	private static final Control MID = new Control("mid", EQ_ROLE, MixerText::db, VoieSettings::withMid);
	private static final Control LOW = new Control("low", EQ_ROLE, MixerText::db, VoieSettings::withLow);
	private static final Control BALANCE = new Control("balance",
			new MixerKnob.Role(STEEL, SliderScale.steps(-VoieSettings.MAX_BALANCE, VoieSettings.MAX_BALANCE)),
			MixerText::balance, VoieSettings::withBalance);
	private static final MixerKnob.Role SEND = new MixerKnob.Role(GREEN, DbStep.SCALE);
	private static final Control REV = new Control("rev", new MixerKnob.Role(VIOLET, DbStep.SCALE), MixerText::db,
			VoieSettings::withRev);

	private VoieStrip() {
	}

	/** A knob of a voie: its text key, its look and steps, how its value reads and how it changes the voie. */
	private record Control(String key, MixerKnob.Role role, IntFunction<Component> value,
			BiFunction<VoieSettings, Integer, VoieSettings> with) {
	}

	/**
	 * Adds the controls of a voie's strip.
	 *
	 * @param sink adds a widget to the screen
	 * @param view the table, its layout and the voies listened to
	 * @param voie the voie, across the table
	 * @param x the strip's left edge
	 * @param y the strip's top
	 */
	static void add(Consumer<AbstractWidget> sink, MixerScreen.View view, int voie, int x, int y) {
		MixerTable table = view.table();
		MixerLayout layout = view.layout();
		VoieSettings now = table.voie(voie);
		int n = voie + 1;
		sink.accept(gain(table, voie, x + KNOB_X, y + MixerLayout.GAIN));
		MixerToggle.Look lowCut = new MixerToggle.Look(MixerText.analogCut(), MixerText.analogCut(), COPPER,
				on -> MixerText.tip("low_cut", new Object[] {MixerText.onOff(on)}, n));
		sink.accept(new MixerToggle(x + 2, y + MixerLayout.LOW_CUT, STRIP_W - 4, lowCut, now.lowCut(),
				on -> table.setVoie(voie, table.voie(voie).withLowCut(on))));
		int eq = y + MixerLayout.EQ;
		sink.accept(knob(table, voie, HIGH, now.highDb(), x + KNOB_X, eq));
		sink.accept(knob(table, voie, MID, now.midDb(), x + KNOB_X, eq + MixerLayout.KNOB_PITCH));
		sink.accept(knob(table, voie, LOW, now.lowDb(), x + KNOB_X, eq + 2 * MixerLayout.KNOB_PITCH));
		for (int aux = 0; aux < table.auxes(); aux++) {
			sink.accept(send(table, voie, aux, x + SEND_X + aux % 2 * SEND_PITCH,
					y + layout.aux() + aux / 2 * MixerLayout.KNOB_PITCH));
		}
		sink.accept(rev(table, voie, x + KNOB_X, y + layout.fx()));
		sink.accept(balance(table, voie, x + KNOB_X, y + layout.balance()));
		buttons(sink, table, voie, x, y + layout.mute(), view.pfl());
		sink.accept(fader(table, voie, new Place(x, y + layout.fader(), layout.faderH())));
	}

	/** A voie's fader, in a strip whose left edge is that of {@code at}. */
	static AmpFader fader(MixerTable table, int voie, Place at) {
		int n = voie + 1;
		return new AmpFader(at.x() + FADER_X, at.y(), at.h(), table.voie(voie).faderDb(),
				db -> MixerText.lines("fader", new Object[] {n, MixerText.db(db)}, n),
				db -> table.setVoie(voie, table.voie(voie).withFader(db))).scaled(DbStep.SCALE).tipped();
	}

	/** Mute, then PFL beside it; PFL stays on this client and is never sent. */
	static void buttons(Consumer<AbstractWidget> sink, MixerTable table, int voie, int x, int y,
			PflSelection pfl) {
		int n = voie + 1;
		MixerToggle.Look mute = new MixerToggle.Look(MixerText.text("mute_short"), MixerText.text("mute_short"), RED,
				on -> MixerText.tip("mute", new Object[] {MixerText.onOff(on)}, n));
		sink.accept(new MixerToggle(x + 2, y, MUTE_W, mute, table.voie(voie).mute(),
				on -> table.setVoie(voie, table.voie(voie).withMute(on))));
		MixerToggle.Look listen = new MixerToggle.Look(MixerText.text("pfl_short"), MixerText.text("pfl_short"), AMBER,
				on -> MixerText.tip("pfl", new Object[] {MixerText.onOff(on)}, n));
		PflEntries.Voie heard = heard(table, voie);
		sink.accept(new MixerToggle(x + 4 + MUTE_W, y, MUTE_W, listen, pfl.has(heard),
				on -> pfl.toggle(heard)));
	}

	/** A voie as the headphones (PFL) know it. */
	private static PflEntries.Voie heard(MixerTable table, int voie) {
		TableStrip strip = new TableStrip(TableStrip.Kind.VOIE, voie);
		BlockPos block = table.block(strip);
		return new PflEntries.Voie(new DevicePos(block.getX(), block.getY(), block.getZ()), table.slot(strip));
	}

	/** A voie's input gain. */
	static MixerKnob gain(MixerTable table, int voie, int x, int y) {
		return knob(table, voie, GAIN, table.voie(voie).gainDb(), x, y);
	}

	/** A voie's balance. */
	static MixerKnob balance(MixerTable table, int voie, int x, int y) {
		return knob(table, voie, BALANCE, table.voie(voie).balance(), x, y);
	}

	/** A voie's send to the reverb. */
	private static MixerKnob rev(MixerTable table, int voie, int x, int y) {
		return knob(table, voie, REV, table.voie(voie).revDb(), x, y);
	}

	private static MixerKnob knob(MixerTable table, int voie, Control control, int value, int x, int y) {
		int n = voie + 1;
		return new MixerKnob(x, y, control.role(), value,
				v -> MixerText.tip(control.key(), new Object[] {control.value().apply(v)}, n),
				v -> table.setVoie(voie, control.with().apply(table.voie(voie), v)));
	}

	/** A voie's send to an Aux. */
	static MixerKnob send(MixerTable table, int voie, int aux, int x, int y) {
		return new MixerKnob(x, y, SEND, table.voie(voie).sends().get(aux),
				db -> MixerText.tip("send", new Object[] {aux + 1, MixerText.db(db)}, voie + 1, aux + 1),
				db -> table.setVoie(voie, table.voie(voie).withSend(aux, db)));
	}

	/**
	 * Draws a voie strip's panel, under its controls.
	 *
	 * @param graphics where to draw
	 * @param layout the screen's layout
	 * @param x the strip's left edge
	 * @param y the strip's top
	 */
	static void back(GuiGraphicsExtractor graphics, MixerLayout layout, int x, int y) {
		AmpPanel.recessed(graphics, x, y, STRIP_W, layout.height());
		graphics.fill(x + 2, y + layout.balance() - 2, x + STRIP_W - 2, y + layout.balance() - 1, RULE);
	}

	/**
	 * Draws a voie strip's labels, LED and meter.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param view the table, its layout and its meters
	 * @param voie the voie, across the table
	 * @param x the strip's left edge
	 * @param y the strip's top
	 */
	static void front(GuiGraphicsExtractor graphics, Font font, MixerScreen.View view, int voie, int x, int y) {
		MixerTable table = view.table();
		MixerLayout layout = view.layout();
		float peak = peak(table, view.meters(), voie);
		head(graphics, font, voie, peak, x, y);
		centred(graphics, font, MixerText.text("page.eq").getString(), x, y + MixerLayout.EQ_HEAD, BLUE);
		centred(graphics, font, MixerText.text("aux_head").getString(), x, y + layout.auxHead(), GREEN);
		centred(graphics, font, MixerText.text("label.reverb_short").getString(), x, y + layout.fxHead(), VIOLET);
		AmpPanel.side(graphics, font, MixerText.text("l"), x + 3, y + layout.balance() + 3, true);
		AmpPanel.side(graphics, font, MixerText.text("r"), x + STRIP_W - 8, y + layout.balance() + 3, false);
		meter(graphics, peak, new Place(x, y + layout.fader(), layout.faderH()));
		level(graphics, font, table.voie(voie), x, y + layout.db());
	}

	/** How loud a voie is now. */
	static float peak(MixerTable table, MixerMeters meters, int voie) {
		TableStrip strip = new TableStrip(TableStrip.Kind.VOIE, voie);
		return meters.peak(table.block(strip), table.slot(strip));
	}

	/** A voie's number, and its LED lit while it has a signal. */
	static void head(GuiGraphicsExtractor graphics, Font font, int voie, float peak, int x, int y) {
		centred(graphics, font, Integer.toString(voie + 1), x, y + 3, COPPER);
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, peak > SIGNAL ? SpeakerSprites.LED_ON
				: SpeakerSprites.LED_OFF, x + STRIP_W - LED - 2, y + 3, LED, LED);
	}

	/** A voie's meter, beside the fader at {@code fader}. */
	static void meter(GuiGraphicsExtractor graphics, float peak, Place fader) {
		int segments = fader.h() / SEGMENT;
		AmpPanel.meter(graphics, fader.x() + METER_X, fader.y() + fader.h(), segments, MeterScale.lit(peak, segments));
	}

	/** A voie's fader level, under its fader. */
	static void level(GuiGraphicsExtractor graphics, Font font, VoieSettings voie, int x, int y) {
		centred(graphics, font, MixerText.shortDb(voie.faderDb()), x, y, TEXT);
	}

	/** A text centred in a strip. */
	static void centred(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
		graphics.text(font, text, x + (STRIP_W - font.width(text) + 1) / 2, y, color, false);
	}
}
