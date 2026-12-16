package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.AmpFader;
import com.ravecraft.mod.client.screen.widget.MixerKnob;
import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.core.mixer.LogSteps;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/** The knobs of a page, each under its label. */
final class PageKnobs {
	private static final int LABEL = 0xFFD0D0D0;
	private static final int KNOB_DY = 9;

	private final List<Cell> cells = new ArrayList<>();

	/** Makes a knob at a place. */
	@FunctionalInterface
	interface Maker {
		MixerKnob at(int x, int y);
	}

	/** A knob and its label, centred in {@code w} pixels from {@code x}, in the page's panel. */
	private record Cell(Component label, Maker knob, int x, int y, int w) {
	}

	/**
	 * A setting of a voie's treatments, as its knob turns it.
	 *
	 * @param key its text key
	 * @param color its dots' colour
	 * @param scale the knob's steps
	 * @param line what its tooltip's first line says, for a step
	 * @param get its step
	 * @param with the settings with another step
	 */
	record Control(String key, int color, AmpFader.Scale scale, IntFunction<Object[]> line,
			ToIntFunction<VoieProcessing> get, BiFunction<VoieProcessing, Integer, VoieProcessing> with) {
	}

	/** The scale of a control that the ear hears in ratios. */
	static AmpFader.Scale log(LogSteps steps) {
		return AmpFader.Scale.linear(0, steps.count());
	}

	/** The maker of a control's knob, for a voie. */
	static Maker of(MixerTable table, int voie, Control control) {
		return (x, y) -> new MixerKnob(x, y, new MixerKnob.Role(control.color(), control.scale()),
				control.get().applyAsInt(table.voie(voie).processing()),
				step -> MixerText.tip(control.key(), control.line().apply(step), voie + 1),
				step -> change(table, voie, now -> control.with().apply(now, step)));
	}

	/** Changes the treatments of a voie. */
	static void change(MixerTable table, int voie, Function<VoieProcessing, VoieProcessing> change) {
		table.setVoie(voie, table.voie(voie).withProcessing(change.apply(table.voie(voie).processing())));
	}

	/** How a page's switch looks: its label, its colour, and a tooltip that tells its state. */
	static MixerToggle.Look toggle(String key, String label, int color, int voie) {
		Component name = MixerText.text("label." + label);
		return new MixerToggle.Look(name, name, color,
				on -> MixerText.tip(key, new Object[] {MixerText.onOff(on)}, voie + 1));
	}

	/** Puts a knob in the page: see {@link Cell}. */
	PageKnobs put(Component label, Maker knob, int x, int y, int w) {
		cells.add(new Cell(label, knob, x, y, w));
		return this;
	}

	/** Puts a knob whose label is a text of the screen. */
	PageKnobs put(String label, Maker knob, int x, int y, int w) {
		return put(MixerText.text("label." + label), knob, x, y, w);
	}

	/** Adds the knobs to a page whose panel is at (x, y). */
	void add(Consumer<AbstractWidget> sink, int x, int y) {
		for (Cell cell : cells) {
			sink.accept(cell.knob().at(x + cell.x() + (cell.w() - MixerKnob.SIZE) / 2, y + cell.y() + KNOB_DY));
		}
	}

	/** Draws their labels. */
	void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		for (Cell cell : cells) {
			int left = x + cell.x() + (cell.w() - font.width(cell.label()) + 1) / 2;
			graphics.text(font, cell.label(), left, y + cell.y(), LABEL, false);
		}
	}
}
