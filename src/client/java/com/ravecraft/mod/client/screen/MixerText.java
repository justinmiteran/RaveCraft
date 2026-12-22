package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.MixerKnob;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.TableStrip;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import com.ravecraft.mod.core.ui.NumberText;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** The words of the mixer screen: its controls' names and values, and what each does. */
final class MixerText {
	private static final String KEY = "screen.ravecraft.mixer.";
	private static final int WHITE = 0xFFFFFFFF;

	private MixerText() {
	}

	/** A text of the screen. */
	static Component text(String key, Object... args) {
		return Component.translatable(KEY + key, args);
	}

	/** A control's tooltip: its name and value, then what it does. */
	static Tooltip tip(String control, Object[] line, Object... hint) {
		return MixerKnob.tip(text(control, line), text(control + ".hint", hint));
	}

	/** A control's name and value, then what it does, as one text. */
	static Component lines(String control, Object[] line, Object... hint) {
		return MixerKnob.lines(text(control, line), text(control + ".hint", hint));
	}

	/** What a hint calls a strip: the voie 3, the Aux 1, the Master. */
	static Component strip(TableStrip strip) {
		return text("strip." + strip.kind().name().toLowerCase(Locale.ROOT), strip.index() + 1);
	}

	/** A strip's name in its page's title. */
	static Component title(TableStrip strip) {
		return switch (strip.kind()) {
			case VOIE -> text("voie", strip.index() + 1);
			case AUX -> text("aux_title", strip.index() + 1);
			case MATRIX -> text("matrix_title", strip.index() + 1);
			case DCA -> text("dca_title", strip.index() + 1);
			case EFFECT -> text("effect_title", strip.index() + 1);
			case MASTER -> text("master_title");
		};
	}

	/** The colour of a strip's name. */
	static int color(TableStrip.Kind kind) {
		return switch (kind) {
			case VOIE -> VoieStrip.COPPER;
			case AUX -> VoieStrip.GREEN;
			case MATRIX -> VoieStrip.TURQUOISE;
			case DCA -> VoieStrip.STEEL;
			case EFFECT -> VoieStrip.VIOLET;
			case MASTER -> WHITE;
		};
	}

	/** A level in decibels, signed, or the word for silent. */
	static Component db(int db) {
		return db <= DbStep.OFF ? text("silent") : Component.literal(signed(db) + " dB");
	}

	/** A level in a wheel's glass: as under a fader, with its unit. */
	static Component level(int db) {
		return Component.literal(db <= DbStep.OFF ? shortDb(db) : signed(db) + " dB");
	}

	/** A gain in decibels, signed, however low. */
	static Component decibels(int db) {
		return Component.literal(signed(db) + " dB");
	}

	/** A compressor's ratio, from tenths. */
	static Component ratio(int tenths) {
		return Component.literal(NumberText.fixed(tenths / 10.0, 1, language()) + ":1");
	}

	/** A Q, from hundredths. */
	static Component q(int hundredths) {
		return Component.literal(NumberText.fixed(hundredths / 100.0, 2, language()));
	}

	/** A frequency: in Hz below 1000, in kHz from 1000. */
	static Component hz(int hz) {
		return Component.literal(NumberText.frequency(hz, language()));
	}

	/** The analog mixer's low cut, on its button. */
	static Component analogCut() {
		return hz(VoieProcessing.FRESH_CUT);
	}

	/** A percentage. */
	static Component percent(int percent) {
		return text("percent", percent);
	}

	/** A time. */
	static Component ms(int ms) {
		return Component.literal(ms + " ms");
	}

	/** A level under a fader: short. */
	static String shortDb(int db) {
		return db <= DbStep.OFF ? "-∞" : signed(db);
	}

	/** A balance: centred, or how far left or right. */
	static Component balance(int balance) {
		if (balance == 0) {
			return text("centre");
		}
		return text(balance < 0 ? "left" : "right", Math.abs(balance));
	}

	/** On or off. */
	static Component onOff(boolean on) {
		return text(on ? "on" : "off");
	}

	/** The game's language, which sets the decimal mark. */
	private static String language() {
		return Minecraft.getInstance().getLanguageManager().getSelected();
	}

	private static String signed(int db) {
		return db > 0 ? "+" + db : Integer.toString(db);
	}
}
