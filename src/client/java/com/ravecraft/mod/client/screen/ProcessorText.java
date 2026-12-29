package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.MixerKnob;
import com.ravecraft.mod.core.processor.ProcessorCurve;
import com.ravecraft.mod.core.processor.ProcessorOutput;
import com.ravecraft.mod.core.processor.ProcessorSource;
import com.ravecraft.mod.core.sockets.ProcessorSockets;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** The words and numbers of the system processor's screen, in the player's language. */
final class ProcessorText {
	private static final String KEY = "screen.ravecraft.processor.";

	private ProcessorText() {
	}

	/** A text of the screen. */
	static Component text(String key, Object... args) {
		return Component.translatable(KEY + key, args);
	}

	/** The name and value of a control, then what it does in grey. */
	static Tooltip tip(String control, Component value, Object... hintArgs) {
		return MixerKnob.tip(text(control, value), text(control + ".hint", hintArgs));
	}

	/** The decimal separator of the player's language. */
	static char decimal() {
		return text("decimal").getString().charAt(0);
	}

	/** A frequency, such as {@code 100 Hz} or {@code 1,2 kHz}. */
	static Component hz(int hz) {
		return Component.literal(ProcessorSockets.hz(hz, decimal()));
	}

	/** A cut under a knob: its frequency, or the word for none. */
	static Component cut(int hz) {
		return hz == ProcessorOutput.CUT_OFF ? text("none") : hz(hz);
	}

	/** A gain under a knob: signed decibels, or minus infinity once off. */
	static Component gain(int db) {
		return db == ProcessorOutput.GAIN_OFF ? Component.literal("-∞") : MixerText.decibels(db);
	}

	/** A gain in a tooltip: signed decibels, or the word for off. */
	static Component gainWord(int db) {
		return db == ProcessorOutput.GAIN_OFF ? text("off") : MixerText.decibels(db);
	}

	/** The inputs an output takes: left, right or both in mono. */
	static Component source(ProcessorSource source) {
		return text("source." + source.id());
	}

	/** The outputs of a group of the curve and the preset they match, such as {@code 1+2 Têtes}. */
	static Component group(ProcessorCurve.Group group) {
		String outputs = group.outputs().stream().map(output -> Integer.toString(output + 1))
				.collect(Collectors.joining("+"));
		return group.preset().map(preset -> text("curve", outputs, text(preset.name().toLowerCase(Locale.ROOT))))
				.orElse(Component.literal(outputs));
	}

	/** What the sockets popup adds under an output socket's first line: its band and its inputs. */
	static List<Component> socketNotes(ProcessorOutput output) {
		return List.of(Component.translatable("screen.ravecraft.sockets.band", ProcessorSockets.bandText(output, decimal())),
				Component.translatable("screen.ravecraft.sockets.source", source(output.source())));
	}
}
