package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.MixerKnob;
import com.ravecraft.mod.core.mixer.DbStep;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** The words of the mixer screen: its controls' names and values, and what each does. */
final class MixerText {
	private static final String KEY = "screen.ravecraft.mixer.";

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

	/** A level in decibels, signed, or the word for silent. */
	static Component db(int db) {
		return db <= DbStep.OFF ? text("silent") : Component.literal(signed(db) + " dB");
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

	private static String signed(int db) {
		return db > 0 ? "+" + db : Integer.toString(db);
	}
}
