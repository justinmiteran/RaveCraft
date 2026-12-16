package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.AmpFader;
import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.core.mixer.EqBand;
import com.ravecraft.mod.core.mixer.EqCurve;
import com.ravecraft.mod.core.mixer.LogSteps;
import com.ravecraft.mod.core.mixer.OutputProcessing;
import com.ravecraft.mod.core.mixer.TableStrip;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

/**
 * The page of an equalizer: the curve of its four bands, and a column of knobs per band.
 *
 * @param <T> the settings the equalizer is in
 */
final class EqPage<T> implements DigitalPage {
	private static final int CURVE_X = 4;
	private static final int CURVE_Y = 14;
	private static final int CURVE_W = 165;
	private static final int CURVE_H = 80;
	private static final int BANDS_X = 172;
	private static final int CELL = 30;
	private static final int TOGGLE_Y = 2;
	private static final int NUMBER_Y = 4;
	private static final int FREQ_Y = 16;
	private static final int GAIN_Y = 42;
	private static final int Q_Y = 68;
	private static final int DOT = 5;

	private final PageTarget<T> target;
	private final Equalizer<T> equalizer;
	private final PageKnobs knobs = new PageKnobs();
	private final FrequencyCurve<T> curve;

	/** Settings with one of their bands replaced. */
	@FunctionalInterface
	private interface WithBand<T> {
		T with(T now, int band, EqBand value);
	}

	/** Where the settings keep their equalizer, and the curve they draw. */
	private record Equalizer<T>(Function<T, List<EqBand>> bands, WithBand<T> with, Function<T, EqCurve> curve) {
		private EqBand band(T settings, int i) {
			return bands.apply(settings).get(i);
		}

		private T change(T settings, int i, UnaryOperator<EqBand> change) {
			return with.with(settings, i, change.apply(band(settings, i)));
		}
	}

	private EqPage(PageTarget<T> target, Equalizer<T> equalizer) {
		this.target = target;
		this.equalizer = equalizer;
		this.curve = new FrequencyCurve<>(CURVE_W, CURVE_H, -VoieSettings.MAX_EQ, VoieSettings.MAX_EQ,
				equalizer.curve());
		for (int band = 0; band < VoieProcessing.BANDS; band++) {
			int x = BANDS_X + band * CELL;
			knobs.put("freq", PageKnobs.of(target, freq(band)), x, FREQ_Y, CELL)
					.put("gain", PageKnobs.of(target, gain(band)), x, GAIN_Y, CELL)
					.put("q", PageKnobs.of(target, q(band)), x, Q_Y, CELL);
		}
	}

	/** The page of a strip; a voie's curve shows its low cut too. */
	static DigitalPage of(MixerTable table, TableStrip strip) {
		if (strip.kind() != TableStrip.Kind.VOIE) {
			return new EqPage<>(PageTarget.output(table, strip), new Equalizer<>(OutputProcessing::bands,
					OutputProcessing::withBand, now -> new EqCurve(now.bands())));
		}
		int voie = strip.index();
		return new EqPage<>(
				new PageTarget<>(() -> table.voie(voie), now -> table.setVoie(voie, now), MixerText.strip(strip)),
				new Equalizer<>(now -> now.processing().bands(),
						(now, band, value) -> now.withProcessing(now.processing().withBand(band, value)), EqCurve::new));
	}

	private PageKnobs.Control<T> freq(int i) {
		return new PageKnobs.Control<>("band_freq", VoieStrip.BLUE, PageKnobs.log(LogSteps.HZ),
				step -> new Object[] {i + 1, MixerText.hz(LogSteps.HZ.value(step))},
				now -> LogSteps.HZ.step(equalizer.band(now, i).hz()),
				(now, step) -> equalizer.change(now, i, band -> band.withHz(LogSteps.HZ.value(step))));
	}

	private PageKnobs.Control<T> gain(int i) {
		return new PageKnobs.Control<>("band_gain", VoieStrip.BLUE,
				AmpFader.Scale.linear(-VoieSettings.MAX_EQ, VoieSettings.MAX_EQ),
				step -> new Object[] {i + 1, MixerText.decibels(step)}, now -> equalizer.band(now, i).gainDb(),
				(now, step) -> equalizer.change(now, i, band -> band.withGain(step)));
	}

	private PageKnobs.Control<T> q(int i) {
		return new PageKnobs.Control<>("band_q", VoieStrip.BLUE, PageKnobs.log(LogSteps.Q),
				step -> new Object[] {i + 1, MixerText.q(LogSteps.Q.value(step))},
				now -> LogSteps.Q.step(equalizer.band(now, i).qHundredths()),
				(now, step) -> equalizer.change(now, i, band -> band.withQ(LogSteps.Q.value(step))));
	}

	@Override
	public void add(Consumer<AbstractWidget> sink, int x, int y) {
		for (int band = 0; band < VoieProcessing.BANDS; band++) {
			if (VoieProcessing.canShelve(band)) {
				sink.accept(shelf(band, x + BANDS_X + band * CELL + 1, y + TOGGLE_Y));
			}
		}
		knobs.add(sink, x, y);
	}

	private MixerToggle shelf(int band, int x, int y) {
		return new MixerToggle(x, y, CELL - 2, PageKnobs.toggle("shelf", "shelf", VoieStrip.BLUE, target.name()),
				equalizer.band(target.now(), band).shelf(),
				on -> target.change(now -> equalizer.change(now, band, old -> old.withShelf(on))));
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		T now = target.now();
		curve.draw(graphics, now, x + CURVE_X, y + CURVE_Y);
		for (int band = 0; band < VoieProcessing.BANDS; band++) {
			int hz = equalizer.band(now, band).hz();
			int left = x + CURVE_X + curve.column(hz) - DOT / 2;
			int top = y + CURVE_Y + curve.row(hz) - DOT / 2;
			graphics.fill(left, top, left + DOT, top + DOT, VoieStrip.BLUE);
			if (!VoieProcessing.canShelve(band)) {
				String number = Integer.toString(band + 1);
				graphics.text(font, number, x + BANDS_X + band * CELL + (CELL - font.width(number) + 1) / 2,
						y + NUMBER_Y, VoieStrip.BLUE, false);
			}
		}
		knobs.draw(graphics, font, x, y);
	}
}
