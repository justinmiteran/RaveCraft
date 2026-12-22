package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.MixerKnob;
import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.core.controls.SliderScale;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.LogSteps;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.ToIntFunction;
import net.minecraft.network.chat.Component;

/** What the wheels of the digital mixer's pages set, and the knobs and switches that set it. */
final class PageKnobs {
	private PageKnobs() {
	}

	/** Makes a knob at a place. */
	@FunctionalInterface
	interface Maker {
		MixerKnob at(int x, int y);
	}

	/**
	 * A setting of a page, as its knob turns it.
	 *
	 * @param key its text key
	 * @param color its dots' colour
	 * @param scale the knob's steps
	 * @param line what its tooltip's first line says, for a step
	 * @param get its step
	 * @param with the settings with another step
	 * @param <T> the page's settings
	 */
	record Control<T>(String key, int color, SliderScale scale, IntFunction<Object[]> line,
			ToIntFunction<T> get, BiFunction<T, Integer, T> with) {
	}

	/** The scale of a control that the ear hears in ratios. */
	static SliderScale log(LogSteps steps) {
		return SliderScale.steps(0, steps.count());
	}

	/** The maker of a control's knob. */
	static <T> Maker of(PageTarget<T> target, Control<T> control) {
		return (x, y) -> new MixerKnob(x, y, new MixerKnob.Role(control.color(), control.scale()),
				control.get().applyAsInt(target.now()),
				step -> MixerText.tip(control.key(), control.line().apply(step), target.name()),
				step -> target.change(now -> control.with().apply(now, step)));
	}

	/**
	 * The control of how much of an effect a strip sends or plays.
	 *
	 * @param key its text key, whose first argument is the effect's number
	 * @param effect the effect, across the table
	 * @param levels the strip's levels, one per effect
	 * @param with the strip with another level
	 * @param <T> the strip's settings
	 * @return the control
	 */
	static <T> Control<T> effect(String key, int effect, Function<T, List<Integer>> levels,
			BiFunction<T, Integer, T> with) {
		return new Control<>(key, VoieStrip.VIOLET, DbStep.SCALE, db -> new Object[] {effect + 1, MixerText.db(db)},
				strip -> levels.apply(strip).get(effect), with);
	}

	/** How a page's switch looks: its label, its colour, and a tooltip that tells its state on a strip. */
	static MixerToggle.Look toggle(String key, String label, int color, Object strip) {
		Component name = MixerText.text("label." + label);
		return new MixerToggle.Look(name, name, color,
				on -> MixerText.tip(key, new Object[] {MixerText.onOff(on)}, strip));
	}
}
