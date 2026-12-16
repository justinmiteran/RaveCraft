package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.AmpFader;
import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.core.mixer.EqBand;
import com.ravecraft.mod.core.mixer.LogSteps;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

/** The page of a voie's equalizer: the curve of its four bands and of its low cut, and a column of knobs per band. */
final class EqPage implements DigitalPage {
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

	private final MixerTable table;
	private final int voie;
	private final PageKnobs knobs = new PageKnobs();
	private final FrequencyCurve curve = new FrequencyCurve(CURVE_W, CURVE_H, -VoieSettings.MAX_EQ, VoieSettings.MAX_EQ);

	/** The page of a voie of the table. */
	EqPage(MixerTable table, int voie) {
		this.table = table;
		this.voie = voie;
		for (int band = 0; band < VoieProcessing.BANDS; band++) {
			int x = BANDS_X + band * CELL;
			knobs.put("freq", PageKnobs.of(table, voie, freq(band)), x, FREQ_Y, CELL)
					.put("gain", PageKnobs.of(table, voie, gain(band)), x, GAIN_Y, CELL)
					.put("q", PageKnobs.of(table, voie, q(band)), x, Q_Y, CELL);
		}
	}

	private static PageKnobs.Control freq(int i) {
		return new PageKnobs.Control("band_freq", VoieStrip.BLUE, PageKnobs.log(LogSteps.HZ),
				step -> new Object[] {i + 1, MixerText.hz(LogSteps.HZ.value(step))},
				voie -> LogSteps.HZ.step(voie.bands().get(i).hz()),
				(voie, step) -> voie.withBand(i, voie.bands().get(i).withHz(LogSteps.HZ.value(step))));
	}

	private static PageKnobs.Control gain(int i) {
		return new PageKnobs.Control("band_gain", VoieStrip.BLUE,
				AmpFader.Scale.linear(-VoieSettings.MAX_EQ, VoieSettings.MAX_EQ),
				step -> new Object[] {i + 1, MixerText.decibels(step)}, voie -> voie.bands().get(i).gainDb(),
				(voie, step) -> voie.withBand(i, voie.bands().get(i).withGain(step)));
	}

	private static PageKnobs.Control q(int i) {
		return new PageKnobs.Control("band_q", VoieStrip.BLUE, PageKnobs.log(LogSteps.Q),
				step -> new Object[] {i + 1, MixerText.q(LogSteps.Q.value(step))},
				voie -> LogSteps.Q.step(voie.bands().get(i).qHundredths()),
				(voie, step) -> voie.withBand(i, voie.bands().get(i).withQ(LogSteps.Q.value(step))));
	}

	private List<EqBand> bands() {
		return table.voie(voie).processing().bands();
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
		return new MixerToggle(x, y, CELL - 2, PageKnobs.toggle("shelf", "shelf", VoieStrip.BLUE, voie),
				bands().get(band).shelf(), on -> PageKnobs.change(table, voie,
						now -> now.withBand(band, now.bands().get(band).withShelf(on))));
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		curve.draw(graphics, table.voie(voie), x + CURVE_X, y + CURVE_Y);
		for (int band = 0; band < VoieProcessing.BANDS; band++) {
			int hz = bands().get(band).hz();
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
