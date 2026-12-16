package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.client.screen.widget.AmpFader;
import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.core.mixer.Compressor;
import com.ravecraft.mod.core.mixer.LevelCurve;
import com.ravecraft.mod.core.mixer.LogSteps;
import com.ravecraft.mod.core.mixer.TableStrip;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

/** The page of a voie's compressor: its curve, its settings, and how far it turns the voie down now. */
final class CompPage implements DigitalPage {
	private static final int PANE_X = 4;
	private static final int ROW_Y = 16;
	private static final int TOGGLE_X = 96;
	private static final int TOGGLE_W = 70;
	private static final int DB_X = 174;
	private static final int TEXT_Y = 18;
	private static final int KNOBS_X = 92;
	private static final int LEVELS_Y = 38;
	private static final int TIMES_Y = 66;
	private static final int CELL = 62;
	private static final PageKnobs.Control<VoieProcessing> THRESHOLD = new PageKnobs.Control<>("comp_threshold",
			VoieStrip.COPPER, AmpFader.Scale.linear(Compressor.MIN_THRESHOLD, 0), step -> new Object[] {MixerText.decibels(step)},
			voie -> voie.comp().thresholdDb(), (voie, step) -> voie.withComp(voie.comp().withThreshold(step)));
	private static final PageKnobs.Control<VoieProcessing> RATIO = new PageKnobs.Control<>("ratio", VoieStrip.COPPER,
			PageKnobs.log(LogSteps.RATIO), step -> new Object[] {MixerText.ratio(LogSteps.RATIO.value(step))},
			voie -> LogSteps.RATIO.step(voie.comp().ratioTenths()),
			(voie, step) -> voie.withComp(voie.comp().withRatio(LogSteps.RATIO.value(step))));
	private static final PageKnobs.Control<VoieProcessing> MAKEUP = new PageKnobs.Control<>("makeup", VoieStrip.COPPER,
			AmpFader.Scale.linear(0, Compressor.MAX_MAKEUP), step -> new Object[] {MixerText.decibels(step)},
			voie -> voie.comp().makeupDb(), (voie, step) -> voie.withComp(voie.comp().withMakeup(step)));
	private static final PageKnobs.Control<VoieProcessing> ATTACK = new PageKnobs.Control<>("attack", VoieStrip.COPPER,
			AmpFader.Scale.linear(1, Compressor.MAX_ATTACK), step -> new Object[] {MixerText.ms(step)},
			voie -> voie.comp().attackMs(), (voie, step) -> voie.withComp(voie.comp().withAttack(step)));
	private static final PageKnobs.Control<VoieProcessing> RELEASE = new PageKnobs.Control<>("release", VoieStrip.COPPER,
			PageKnobs.log(LogSteps.RELEASE), step -> new Object[] {MixerText.ms(LogSteps.RELEASE.value(step))},
			voie -> LogSteps.RELEASE.step(voie.comp().releaseMs()),
			(voie, step) -> voie.withComp(voie.comp().withRelease(LogSteps.RELEASE.value(step))));

	private final MixerTable table;
	private final MixerMeters meters;
	private final int voie;
	private final PageTarget<VoieProcessing> target;
	private final PageKnobs knobs = new PageKnobs();

	/** The page of a voie of the table. */
	CompPage(MixerTable table, MixerMeters meters, int voie) {
		this.table = table;
		this.meters = meters;
		this.voie = voie;
		this.target = PageTarget.voie(table, voie);
		knobs.put("threshold", PageKnobs.of(target, THRESHOLD), KNOBS_X, LEVELS_Y, CELL)
				.put("ratio", PageKnobs.of(target, RATIO), KNOBS_X + CELL, LEVELS_Y, CELL)
				.put("gain", PageKnobs.of(target, MAKEUP), KNOBS_X + 2 * CELL, LEVELS_Y, CELL)
				.put("attack", PageKnobs.of(target, ATTACK), KNOBS_X, TIMES_Y, CELL)
				.put("release", PageKnobs.of(target, RELEASE), KNOBS_X + CELL, TIMES_Y, CELL);
	}

	private Compressor comp() {
		return target.now().comp();
	}

	@Override
	public void add(Consumer<AbstractWidget> sink, int x, int y) {
		sink.accept(new MixerToggle(x + TOGGLE_X, y + ROW_Y, TOGGLE_W,
				PageKnobs.toggle("comp", "comp", VoieStrip.COPPER, target.name()), comp().on(),
				on -> target.change(now -> now.withComp(now.comp().withOn(on)))));
		knobs.add(sink, x, y);
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		Compressor comp = comp();
		TableStrip strip = new TableStrip(TableStrip.Kind.VOIE, voie);
		int reduction = Math.round(meters.reductionDb(table.block(strip), table.slot(strip)));
		ReductionPane.draw(graphics, x + PANE_X, y + ROW_Y, in -> LevelCurve.comp(comp, in), reduction);
		if (comp.on()) {
			graphics.text(font, MixerText.decibels(-reduction), x + DB_X, y + TEXT_Y, VoieStrip.COPPER, false);
		}
		knobs.draw(graphics, font, x, y);
	}
}
