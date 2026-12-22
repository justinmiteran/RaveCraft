package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.core.controls.SliderScale;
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
	private static final PageKnobs.Control<VoieProcessing> THRESHOLD = new PageKnobs.Control<>("comp_threshold",
			VoieStrip.COPPER, SliderScale.steps(Compressor.MIN_THRESHOLD, 0), step -> new Object[] {MixerText.decibels(step)},
			voie -> voie.comp().thresholdDb(), (voie, step) -> voie.withComp(voie.comp().withThreshold(step)));
	private static final PageKnobs.Control<VoieProcessing> RATIO = new PageKnobs.Control<>("ratio", VoieStrip.COPPER,
			PageKnobs.log(LogSteps.RATIO), step -> new Object[] {MixerText.ratio(LogSteps.RATIO.value(step))},
			voie -> LogSteps.RATIO.step(voie.comp().ratioTenths()),
			(voie, step) -> voie.withComp(voie.comp().withRatio(LogSteps.RATIO.value(step))));
	private static final PageKnobs.Control<VoieProcessing> MAKEUP = new PageKnobs.Control<>("makeup", VoieStrip.COPPER,
			SliderScale.steps(0, Compressor.MAX_MAKEUP), step -> new Object[] {MixerText.decibels(step)},
			voie -> voie.comp().makeupDb(), (voie, step) -> voie.withComp(voie.comp().withMakeup(step)));
	private static final PageKnobs.Control<VoieProcessing> ATTACK = new PageKnobs.Control<>("attack", VoieStrip.COPPER,
			SliderScale.steps(1, Compressor.MAX_ATTACK), step -> new Object[] {MixerText.ms(step)},
			voie -> voie.comp().attackMs(), (voie, step) -> voie.withComp(voie.comp().withAttack(step)));
	private static final PageKnobs.Control<VoieProcessing> RELEASE = new PageKnobs.Control<>("release", VoieStrip.COPPER,
			PageKnobs.log(LogSteps.RELEASE), step -> new Object[] {MixerText.ms(LogSteps.RELEASE.value(step))},
			voie -> LogSteps.RELEASE.step(voie.comp().releaseMs()),
			(voie, step) -> voie.withComp(voie.comp().withRelease(LogSteps.RELEASE.value(step))));

	private final MixerTable table;
	private final MixerMeters meters;
	private final int voie;
	private final PageTarget<VoieProcessing> target;
	private final WheelRow wheels = new WheelRow();

	/** The page of a voie of the table. */
	CompPage(MixerTable table, MixerMeters meters, int voie) {
		this.table = table;
		this.meters = meters;
		this.voie = voie;
		this.target = PageTarget.voie(table, voie);
		wheels.put("threshold", target, THRESHOLD, now -> MixerText.decibels(now.comp().thresholdDb()))
				.put("ratio", target, RATIO, now -> MixerText.ratio(now.comp().ratioTenths()))
				.put("attack", target, ATTACK, now -> MixerText.ms(now.comp().attackMs()))
				.put("release", target, RELEASE, now -> MixerText.ms(now.comp().releaseMs()))
				.put("gain", target, MAKEUP, now -> MixerText.decibels(now.comp().makeupDb()))
				.toggle(PageKnobs.toggle("comp", "comp", VoieStrip.COPPER, target.name()), comp().on(),
						on -> target.change(now -> now.withComp(now.comp().withOn(on))));
	}

	private Compressor comp() {
		return target.now().comp();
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
	public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		Compressor comp = comp();
		TableStrip strip = new TableStrip(TableStrip.Kind.VOIE, voie);
		int reduction = Math.round(meters.reductionDb(table.block(strip), table.slot(strip)));
		CurvePane.levels(graphics, font, x, y, in -> LevelCurve.comp(comp, in));
		ReductionPane.draw(graphics, font, x + ReductionPane.X, y + ReductionPane.Y, reduction, comp.on());
		wheels.draw(graphics, font, x, y);
	}
}
