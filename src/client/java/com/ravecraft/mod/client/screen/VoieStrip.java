package com.ravecraft.mod.client.screen;

import static com.ravecraft.mod.client.screen.MixerLayout.STRIP_W;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.client.screen.widget.AmpFader;
import com.ravecraft.mod.client.screen.widget.AmpPanel;
import com.ravecraft.mod.client.screen.widget.MixerKnob;
import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.mixer.MeterScale;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/**
 * A voie strip of the mixer screen, top to bottom: its number and signal LED, gain, 80 Hz low cut, treble, mid and
 * bass, the Aux sends in a grid two wide, the place kept for the reverb send, balance, mute (with the place kept for
 * PFL), then the fader and its meter.
 */
final class VoieStrip {
	static final int COPPER = SpeakerSprites.COPPER;
	static final int BLUE = 0xFF508CE6;
	static final int GREEN = 0xFF50BE50;
	private static final int STEEL = 0xFFAFAFB6;
	private static final int RED = 0xFFC83C30;
	private static final int RULE = 0xFF46464C;
	private static final int TEXT = 0xFFFFFFFF;
	private static final int KNOB_X = (STRIP_W - MixerKnob.SIZE) / 2;
	private static final int SEND_X = 2;
	private static final int SEND_PITCH = 15;
	private static final int MUTE_W = 13;
	private static final int FADER_X = 6;
	private static final int METER_X = 18;
	private static final int LED = 5;
	private static final float SIGNAL = 0.001f;

	private static final Control GAIN = new Control("gain",
			new MixerKnob.Role(COPPER, AmpFader.Scale.linear(-VoieSettings.MAX_GAIN, VoieSettings.MAX_GAIN)),
			MixerText::db, VoieSettings::withGain);
	private static final MixerKnob.Role EQ_ROLE = new MixerKnob.Role(BLUE,
			AmpFader.Scale.linear(-VoieSettings.MAX_EQ, VoieSettings.MAX_EQ));
	private static final Control HIGH = new Control("high", EQ_ROLE, MixerText::db, VoieSettings::withHigh);
	private static final Control MID = new Control("mid", EQ_ROLE, MixerText::db, VoieSettings::withMid);
	private static final Control LOW = new Control("low", EQ_ROLE, MixerText::db, VoieSettings::withLow);
	private static final Control BALANCE = new Control("balance",
			new MixerKnob.Role(STEEL, AmpFader.Scale.linear(-VoieSettings.MAX_BALANCE, VoieSettings.MAX_BALANCE)),
			MixerText::balance, VoieSettings::withBalance);
	private static final MixerKnob.Role SEND = new MixerKnob.Role(GREEN, AmpFader.Scale.DB);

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
	 * @param table the table
	 * @param layout the screen's layout
	 * @param voie the voie, across the table
	 * @param x the strip's left edge
	 * @param y the strip's top
	 */
	static void add(Consumer<AbstractWidget> sink, MixerTable table, MixerLayout layout, int voie, int x, int y) {
		VoieSettings now = table.voie(voie);
		int n = voie + 1;
		sink.accept(knob(table, voie, GAIN, now.gainDb(), x + KNOB_X, y + MixerLayout.GAIN));
		MixerToggle.Look lowCut = new MixerToggle.Look(Component.literal("80 Hz"), Component.literal("80 Hz"), COPPER,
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
		sink.accept(knob(table, voie, BALANCE, now.balance(), x + KNOB_X, y + layout.balance()));
		MixerToggle.Look mute = new MixerToggle.Look(Component.literal("M"), Component.literal("M"), RED,
				on -> MixerText.tip("mute", new Object[] {MixerText.onOff(on)}, n));
		sink.accept(new MixerToggle(x + 2, y + layout.mute(), MUTE_W, mute, now.mute(),
				on -> table.setVoie(voie, table.voie(voie).withMute(on))));
		sink.accept(new AmpFader(x + FADER_X, y + layout.fader(), MixerLayout.FADER_H, now.faderDb(),
				db -> MixerText.lines("fader", new Object[] {n, MixerText.db(db)}, n),
				db -> table.setVoie(voie, table.voie(voie).withFader(db))).scaled(AmpFader.Scale.DB).tipped());
	}

	private static MixerKnob knob(MixerTable table, int voie, Control control, int value, int x, int y) {
		int n = voie + 1;
		return new MixerKnob(x, y, control.role(), value,
				v -> MixerText.tip(control.key(), new Object[] {control.value().apply(v)}, n),
				v -> table.setVoie(voie, control.with().apply(table.voie(voie), v)));
	}

	private static MixerKnob send(MixerTable table, int voie, int aux, int x, int y) {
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
		MixerMeters.Tap tap = view.meters().tap(table.voieBlock(voie), table.voieSlot(voie));
		centred(graphics, font, Integer.toString(voie + 1), x, y + 3, COPPER);
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, tap.peak() > SIGNAL ? SpeakerSprites.LED_ON
				: SpeakerSprites.LED_OFF, x + STRIP_W - LED - 2, y + 3, LED, LED);
		centred(graphics, font, "EQ", x, y + MixerLayout.EQ_HEAD, BLUE);
		centred(graphics, font, "Aux", x, y + layout.auxHead(), GREEN);
		graphics.text(font, MixerText.text("l"), x + 3, y + layout.balance() + 3, COPPER, false);
		graphics.text(font, MixerText.text("r"), x + STRIP_W - 8, y + layout.balance() + 3, BLUE, false);
		int segments = MixerLayout.FADER_H / 3;
		AmpPanel.meter(graphics, x + METER_X, y + layout.fader() + MixerLayout.FADER_H, segments,
				MeterScale.lit(tap.peak(), segments));
		centred(graphics, font, MixerText.shortDb(table.voie(voie).faderDb()), x, y + layout.db(), TEXT);
	}

	/** A text centred in a strip. */
	static void centred(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
		graphics.text(font, text, x + (STRIP_W - font.width(text) + 1) / 2, y, color, false);
	}
}
