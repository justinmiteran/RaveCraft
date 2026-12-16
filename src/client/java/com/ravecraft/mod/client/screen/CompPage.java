package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.client.screen.widget.AmpFader;
import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.core.mixer.Compressor;
import com.ravecraft.mod.core.mixer.LevelCurve;
import com.ravecraft.mod.core.mixer.LogSteps;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

/** The page of a voie's compressor: its curve, its settings, and how far it turns the voie down now. */
final class CompPage implements DigitalPage {
	private static final int CURVE_X = 4;
	private static final int ROW_Y = 16;
	private static final int CURVE = 76;
	private static final int BAR_X = 84;
	private static final int BAR_W = 4;
	/** A segment of the bar stands for 1 dB. */
	private static final int SEGMENTS = 25;
	private static final int SEGMENT = 3;
	private static final int UNLIT = 0xFF3A261A;
	private static final int TOGGLE_X = 96;
	private static final int TOGGLE_W = 70;
	private static final int DB_X = 174;
	private static final int TEXT_Y = 18;
	private static final int KNOBS_X = 92;
	private static final int LEVELS_Y = 38;
	private static final int TIMES_Y = 66;
	private static final int CELL = 62;
	private static final PageKnobs.Control THRESHOLD = new PageKnobs.Control("comp_threshold", VoieStrip.COPPER,
			AmpFader.Scale.linear(Compressor.MIN_THRESHOLD, 0), step -> new Object[] {MixerText.decibels(step)},
			voie -> voie.comp().thresholdDb(), (voie, step) -> voie.withComp(voie.comp().withThreshold(step)));
	private static final PageKnobs.Control RATIO = new PageKnobs.Control("ratio", VoieStrip.COPPER,
			PageKnobs.log(LogSteps.RATIO), step -> new Object[] {MixerText.ratio(LogSteps.RATIO.value(step))},
			voie -> LogSteps.RATIO.step(voie.comp().ratioTenths()),
			(voie, step) -> voie.withComp(voie.comp().withRatio(LogSteps.RATIO.value(step))));
	private static final PageKnobs.Control MAKEUP = new PageKnobs.Control("makeup", VoieStrip.COPPER,
			AmpFader.Scale.linear(0, Compressor.MAX_MAKEUP), step -> new Object[] {MixerText.decibels(step)},
			voie -> voie.comp().makeupDb(), (voie, step) -> voie.withComp(voie.comp().withMakeup(step)));
	private static final PageKnobs.Control ATTACK = new PageKnobs.Control("attack", VoieStrip.COPPER,
			AmpFader.Scale.linear(1, Compressor.MAX_ATTACK), step -> new Object[] {MixerText.ms(step)},
			voie -> voie.comp().attackMs(), (voie, step) -> voie.withComp(voie.comp().withAttack(step)));
	private static final PageKnobs.Control RELEASE = new PageKnobs.Control("release", VoieStrip.COPPER,
			PageKnobs.log(LogSteps.RELEASE), step -> new Object[] {MixerText.ms(LogSteps.RELEASE.value(step))},
			voie -> LogSteps.RELEASE.step(voie.comp().releaseMs()),
			(voie, step) -> voie.withComp(voie.comp().withRelease(LogSteps.RELEASE.value(step))));

	private final MixerTable table;
	private final MixerMeters meters;
	private final int voie;
	private final PageKnobs knobs = new PageKnobs();

	/** The page of a voie of the table. */
	CompPage(MixerTable table, MixerMeters meters, int voie) {
		this.table = table;
		this.meters = meters;
		this.voie = voie;
		knobs.put("threshold", PageKnobs.of(table, voie, THRESHOLD), KNOBS_X, LEVELS_Y, CELL)
				.put("ratio", PageKnobs.of(table, voie, RATIO), KNOBS_X + CELL, LEVELS_Y, CELL)
				.put("gain", PageKnobs.of(table, voie, MAKEUP), KNOBS_X + 2 * CELL, LEVELS_Y, CELL)
				.put("attack", PageKnobs.of(table, voie, ATTACK), KNOBS_X, TIMES_Y, CELL)
				.put("release", PageKnobs.of(table, voie, RELEASE), KNOBS_X + CELL, TIMES_Y, CELL);
	}

	private Compressor comp() {
		return table.voie(voie).processing().comp();
	}

	@Override
	public void add(Consumer<AbstractWidget> sink, int x, int y) {
		sink.accept(new MixerToggle(x + TOGGLE_X, y + ROW_Y, TOGGLE_W,
				PageKnobs.toggle("comp", "comp", VoieStrip.COPPER, voie), comp().on(),
				on -> PageKnobs.change(table, voie, now -> now.withComp(now.comp().withOn(on)))));
		knobs.add(sink, x, y);
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		Compressor comp = comp();
		CurvePane.levels(graphics, x + CURVE_X, y + ROW_Y, CURVE, in -> LevelCurve.comp(comp, in));
		int reduction = Math.round(meters.reductionDb(table.voieBlock(voie), table.voieSlot(voie)));
		for (int i = 0; i < SEGMENTS; i++) {
			int top = y + ROW_Y + i * SEGMENT;
			graphics.fill(x + BAR_X, top, x + BAR_X + BAR_W, top + 2, i < reduction ? VoieStrip.COPPER : UNLIT);
		}
		if (comp.on()) {
			graphics.text(font, MixerText.decibels(-reduction), x + DB_X, y + TEXT_Y, VoieStrip.COPPER, false);
		}
		knobs.draw(graphics, font, x, y);
	}
}
