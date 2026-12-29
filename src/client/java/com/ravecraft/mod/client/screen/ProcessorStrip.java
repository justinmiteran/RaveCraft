package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.MixerKnob;
import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.controls.SliderScale;
import com.ravecraft.mod.core.dsp.Limiter;
import com.ravecraft.mod.core.mixer.LogSteps;
import com.ravecraft.mod.core.processor.ProcessorOutput;
import com.ravecraft.mod.core.processor.ProcessorPreset;
import java.util.List;
import java.util.Locale;
import java.util.function.IntFunction;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/**
 * The controls of one output of the processor's screen, top to bottom: the two input sockets it takes, its gain, low
 * cut, high cut and limiter knobs, its mute and the two presets. {@link ProcessorStripView} draws the rest.
 */
final class ProcessorStrip {
	/** The width of a strip. */
	static final int W = 68;
	/** The height of a strip. */
	static final int H = 141;
	static final int JACK_Y = 14;
	static final int JACK_A_X = 20;
	static final int JACK_B_X = 41;
	static final int KNOB_X = 3;
	static final int KNOB_Y = 36;
	static final int KNOB_PITCH = 15;
	static final int KNOBS = 4;
	private static final int TOGGLE_X = 3;
	private static final int TOGGLE_W = 62;
	private static final int MUTE_Y = 98;
	private static final int TOPS_Y = 112;
	private static final int SUBS_Y = 126;
	private static final int PRESET_HZ = 100;
	private static final LogSteps LOW = new LogSteps(ProcessorOutput.LOW_CUT_MIN, ProcessorOutput.LOW_CUT_MAX, 28,
			List.of(PRESET_HZ));
	private static final LogSteps HIGH = new LogSteps(ProcessorOutput.HIGH_CUT_MIN, ProcessorOutput.HIGH_CUT_MAX, 60,
			List.of(PRESET_HZ));
	private static final int LIMITER_OFF = ProcessorOutput.MIN_THRESHOLD - 1;

	/** What a strip reads and changes. */
	interface Host {
		/**
		 * The output now.
		 *
		 * @param index the output, from 0
		 * @return its settings
		 */
		ProcessorOutput output(int index);

		/**
		 * Sets an output.
		 *
		 * @param index the output, from 0
		 * @param value its new settings
		 * @param redraw whether the other controls must show them: a preset or a source moves several
		 */
		void change(int index, ProcessorOutput value, boolean redraw);
	}

	/**
	 * A strip's controls.
	 *
	 * @param widgets all of them
	 * @param presets its two preset toggles
	 */
	record Controls(List<AbstractWidget> widgets, Presets presets) {
	}

	/**
	 * The two preset toggles of a strip.
	 *
	 * @param tops the « Têtes » toggle
	 * @param subs the « Caissons » toggle
	 */
	record Presets(MixerToggle tops, MixerToggle subs) {
		/**
		 * Lights each toggle while the output matches its preset: a knob may have moved it off since.
		 *
		 * @param output the output now
		 */
		void show(ProcessorOutput output) {
			tops.show(output.with(ProcessorPreset.TOPS).equals(output));
			subs.show(output.with(ProcessorPreset.SUBS).equals(output));
		}
	}

	private ProcessorStrip() {
	}

	/**
	 * The controls of a strip.
	 *
	 * @param host the screen
	 * @param index the output, from 0
	 * @param x the strip's left edge
	 * @param y the strip's top
	 * @return its widgets
	 */
	static Controls widgets(Host host, int index, int x, int y) {
		ProcessorOutput now = host.output(index);
		Presets presets = new Presets(preset(host, index, ProcessorPreset.TOPS, x, y + TOPS_Y),
				preset(host, index, ProcessorPreset.SUBS, x, y + SUBS_Y));
		return new Controls(List.of(jack(host, index, 0, x + JACK_A_X, y + JACK_Y), jack(host, index, 1, x + JACK_B_X, y + JACK_Y),
				knob(x + KNOB_X, knobY(y, 0), SliderScale.steps(ProcessorOutput.GAIN_OFF, ProcessorOutput.MAX_GAIN), now.gain(),
						v -> ProcessorText.tip("gain", ProcessorText.gainWord(v)),
						v -> host.change(index, host.output(index).withGain(v), false)),
				knob(x + KNOB_X, knobY(y, 1), SliderScale.steps(0, LOW.count() + 1), lowStep(now.lowCutHz()),
						v -> ProcessorText.tip("low_cut", ProcessorText.cut(lowHz(v))),
						v -> host.change(index, host.output(index).withLowCutHz(lowHz(v)), false)),
				knob(x + KNOB_X, knobY(y, 2), SliderScale.steps(0, HIGH.count() + 1), highStep(now.highCutHz()),
						v -> ProcessorText.tip("high_cut", ProcessorText.cut(highHz(v))),
						v -> host.change(index, host.output(index).withHighCutHz(highHz(v)), false)),
				knob(x + KNOB_X, knobY(y, 3), SliderScale.steps(LIMITER_OFF, 0), threshold(now.limiter()),
						v -> ProcessorText.tip("limiter", limiterText(v)),
						v -> host.change(index, host.output(index).withLimiter(limiter(host.output(index).limiter(), v)), false)),
				new MixerToggle(x + TOGGLE_X, y + MUTE_Y, TOGGLE_W, new MixerToggle.Look(ProcessorText.text("mute.label"),
						ProcessorText.text("mute.label"), VoieStrip.RED,
						on -> ProcessorText.tip("mute", ProcessorText.text(on ? "yes" : "no"))), now.muted(),
						on -> host.change(index, host.output(index).withMuted(on), false)),
				presets.tops(), presets.subs()), presets);
	}

	/**
	 * The text under a knob, as the screen shows it beside it.
	 *
	 * @param output the output
	 * @param knob the knob, from 0 (gain) to 3 (limiter)
	 * @return its value
	 */
	static Component value(ProcessorOutput output, int knob) {
		return switch (knob) {
			case 0 -> ProcessorText.gain(output.gain());
			case 1 -> ProcessorText.cut(output.lowCutHz());
			case 2 -> ProcessorText.cut(output.highCutHz());
			default -> limiterText(threshold(output.limiter()));
		};
	}

	private static ProcessorJack jack(Host host, int index, int input, int x, int y) {
		ProcessorOutput now = host.output(index);
		Tooltip tip = MixerKnob.tip(ProcessorText.text("source", index + 1, ProcessorText.source(now.source())),
				ProcessorText.text("source.hint"));
		return new ProcessorJack(x, y, input, () -> host.output(index).source().takes(input),
				tip,
				() -> host.change(index, host.output(index).withSource(host.output(index).source().toggled(input)), true));
	}

	private static MixerKnob knob(int x, int y, SliderScale scale, int value, IntFunction<Tooltip> tip,
			IntConsumer onChange) {
		return new MixerKnob(x, y, new MixerKnob.Role(SpeakerSprites.COPPER, scale), value, tip, onChange);
	}

	private static int knobY(int y, int row) {
		return y + KNOB_Y + row * KNOB_PITCH;
	}

	private static MixerToggle preset(Host host, int index, ProcessorPreset preset, int x, int y) {
		String id = preset.name().toLowerCase(Locale.ROOT);
		ProcessorOutput now = host.output(index);
		return new MixerToggle(x + TOGGLE_X, y, TOGGLE_W, new MixerToggle.Look(ProcessorText.text(id),
				ProcessorText.text(id), SpeakerSprites.COPPER,
				on -> MixerKnob.tip(ProcessorText.text(id + ".tip"), ProcessorText.text("preset.hint"))),
				now.with(preset).equals(now), on -> host.change(index, host.output(index).with(preset), true));
	}

	private static int lowStep(int hz) {
		return hz == ProcessorOutput.CUT_OFF ? 0 : LOW.step(hz) + 1;
	}

	private static int lowHz(int step) {
		return step == 0 ? ProcessorOutput.CUT_OFF : LOW.value(step - 1);
	}

	/** The high cut runs the other way: its last step, past 20 kHz, cuts nothing. */
	private static int highStep(int hz) {
		return hz == ProcessorOutput.CUT_OFF ? HIGH.count() + 1 : HIGH.step(hz);
	}

	private static int highHz(int step) {
		return step > HIGH.count() ? ProcessorOutput.CUT_OFF : HIGH.value(step);
	}

	private static int threshold(Limiter limiter) {
		return limiter.on() ? limiter.thresholdDb() : LIMITER_OFF;
	}

	private static Limiter limiter(Limiter was, int value) {
		return value == LIMITER_OFF ? was.withOn(false) : was.withOn(true).withThreshold(value);
	}

	private static Component limiterText(int value) {
		return value == LIMITER_OFF ? ProcessorText.text("none") : MixerText.decibels(value);
	}
}
