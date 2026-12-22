package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.core.controls.SliderScale;
import com.ravecraft.mod.core.mixer.LevelCurve;
import com.ravecraft.mod.core.mixer.Limiter;
import com.ravecraft.mod.core.mixer.LogSteps;
import com.ravecraft.mod.core.mixer.OutputProcessing;
import com.ravecraft.mod.core.mixer.TableStrip;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

/** The page of an output's limiter: its curve, its settings, and how far it turns the output down now. */
final class LimiterPage implements DigitalPage {
	private static final PageKnobs.Control<OutputProcessing> THRESHOLD = new PageKnobs.Control<>("limiter_threshold",
			VoieStrip.COPPER, SliderScale.steps(Limiter.MIN_THRESHOLD, 0),
			step -> new Object[] {MixerText.decibels(step)}, output -> output.limiter().thresholdDb(),
			(output, step) -> output.withLimiter(output.limiter().withThreshold(step)));
	private static final PageKnobs.Control<OutputProcessing> RELEASE = new PageKnobs.Control<>("limiter_release",
			VoieStrip.COPPER, PageKnobs.log(LogSteps.RELEASE),
			step -> new Object[] {MixerText.ms(LogSteps.RELEASE.value(step))},
			output -> LogSteps.RELEASE.step(output.limiter().releaseMs()),
			(output, step) -> output.withLimiter(output.limiter().withRelease(LogSteps.RELEASE.value(step))));

	private final MixerTable table;
	private final MixerMeters meters;
	private final TableStrip strip;
	private final PageTarget<OutputProcessing> target;
	private final WheelRow wheels = new WheelRow();

	/** The page of an Aux or of the Master. */
	LimiterPage(MixerTable table, MixerMeters meters, TableStrip strip) {
		this.table = table;
		this.meters = meters;
		this.strip = strip;
		this.target = PageTarget.output(table, strip);
		wheels.put("threshold", target, THRESHOLD, now -> MixerText.decibels(now.limiter().thresholdDb()))
				.put("release", target, RELEASE, now -> MixerText.ms(now.limiter().releaseMs()))
				.toggle(PageKnobs.toggle("limiter", "limiter", VoieStrip.COPPER, target.name()), limiter().on(),
						on -> target.change(now -> now.withLimiter(now.limiter().withOn(on))));
	}

	private Limiter limiter() {
		return target.now().limiter();
	}

	private int reduction() {
		int slot = strip.kind() == TableStrip.Kind.MASTER ? MixerMeters.MASTER_L : MixerMeters.aux(table.slot(strip));
		return Math.round(meters.reductionDb(table.block(strip), slot));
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
		Limiter limiter = limiter();
		CurvePane.levels(graphics, font, x, y, in -> LevelCurve.limiter(limiter, in));
		ReductionPane.draw(graphics, font, x + ReductionPane.X, y + ReductionPane.Y, reduction(), limiter.on());
		wheels.draw(graphics, font, x, y);
	}
}
