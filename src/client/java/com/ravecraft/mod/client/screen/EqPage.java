package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.core.controls.SliderScale;
import com.ravecraft.mod.core.mixer.EqBand;
import com.ravecraft.mod.core.mixer.LogSteps;
import com.ravecraft.mod.core.mixer.TableStrip;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.OptionalInt;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * The page of an equalizer: the curve of its four bands, and the wheels of one of them, which a wheel or a press on
 * the curve chooses.
 *
 * @param <T> the settings the equalizer is in
 */
final class EqPage<T> implements DigitalPage {
	private static final PageKnobs.Control<Integer> BAND = new PageKnobs.Control<>("band", VoieStrip.BLUE,
			SliderScale.steps(0, VoieProcessing.BANDS - 1), step -> new Object[] {step + 1}, band -> band,
			(band, step) -> step);

	private final PageTarget<T> target;
	private final BandTarget<T> equalizer;
	private final PageView view;
	private final WheelRow wheels = new WheelRow();
	private final BandCurve<T> curve;
	private @Nullable MixerToggle shelf;

	/** The page of an equalizer, on the band {@code view} remembers. */
	private EqPage(BandTarget<T> equalizer, PageView view) {
		this.target = equalizer.settings();
		this.equalizer = equalizer;
		this.view = view;
		this.curve = new BandCurve<>(equalizer.bands(), equalizer.curve());
		wheels.put("band", new PageTarget<>(view::band, this::show, target.name()), BAND,
						band -> Component.literal(Integer.toString(band + 1)))
				.put("freq", target, freq(), now -> MixerText.hz(band(now).hz()))
				.put("gain", target, gain(), now -> MixerText.decibels(band(now).gainDb()))
				.put("q", target, q(), now -> MixerText.q(band(now).qHundredths()))
				.button(this::shelf);
	}

	/** The page of a strip. */
	static DigitalPage of(PageContext from, TableStrip strip) {
		return strip.kind() == TableStrip.Kind.VOIE
				? new EqPage<>(BandTarget.voie(from.table(), strip), from.view())
				: new EqPage<>(BandTarget.output(from.table(), strip), from.view());
	}

	/** The band the wheels set. */
	private EqBand band(T settings) {
		return equalizer.band(settings, view.band());
	}

	private T change(T settings, UnaryOperator<EqBand> change) {
		return equalizer.change(settings, view.band(), change);
	}

	/** Gives the wheels another band, without making them again: the player may be turning one. */
	private void show(int band) {
		view.band(band);
		wheels.refresh();
		if (shelf != null) {
			shelf.show(band(target.now()).shelf());
			shelf.active = VoieProcessing.canShelve(band);
		}
	}

	private PageKnobs.Control<T> freq() {
		return new PageKnobs.Control<>("band_freq", VoieStrip.BLUE, PageKnobs.log(LogSteps.HZ),
				step -> new Object[] {view.band() + 1, MixerText.hz(LogSteps.HZ.value(step))},
				now -> LogSteps.HZ.step(band(now).hz()),
				(now, step) -> change(now, band -> band.withHz(LogSteps.HZ.value(step))));
	}

	private PageKnobs.Control<T> gain() {
		return new PageKnobs.Control<>("band_gain", VoieStrip.BLUE,
				SliderScale.steps(-VoieSettings.MAX_EQ, VoieSettings.MAX_EQ),
				step -> new Object[] {view.band() + 1, MixerText.decibels(step)}, now -> band(now).gainDb(),
				(now, step) -> change(now, band -> band.withGain(step)));
	}

	private PageKnobs.Control<T> q() {
		return new PageKnobs.Control<>("band_q", VoieStrip.BLUE, PageKnobs.log(LogSteps.Q),
				step -> new Object[] {view.band() + 1, MixerText.q(LogSteps.Q.value(step))},
				now -> LogSteps.Q.step(band(now).qHundredths()),
				(now, step) -> change(now, band -> band.withQ(LogSteps.Q.value(step))));
	}

	/** The switch that makes the band a shelf; only the two bands at the ends can be one. */
	private AbstractWidget shelf(ScreenRectangle at) {
		shelf = WheelRow.toggle(at, PageKnobs.toggle("shelf", "shelf", VoieStrip.BLUE, target.name()),
				band(target.now()).shelf(), on -> target.change(now -> change(now, band -> band.withShelf(on))));
		shelf.active = VoieProcessing.canShelve(view.band());
		return shelf;
	}

	@Override
	public boolean wheels() {
		return true;
	}

	@Override
	public void add(Consumer<AbstractWidget> sink, int x, int y) {
		wheels.add(sink, x, y);
	}

	@Override
	public boolean click(double x, double y) {
		OptionalInt band = curve.at(target.now(), x, y);
		band.ifPresent(this::show);
		return band.isPresent();
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		curve.draw(graphics, font, target.now(), view.band(), x, y);
		wheels.draw(graphics, font, x, y);
	}
}
