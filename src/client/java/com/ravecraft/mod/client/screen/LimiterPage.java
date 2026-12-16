package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.client.screen.widget.AmpFader;
import com.ravecraft.mod.client.screen.widget.MixerToggle;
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
	private static final int PANE_X = 4;
	private static final int ROW_Y = 16;
	private static final int TOGGLE_X = 96;
	private static final int TOGGLE_W = 56;
	private static final int DB_X = 160;
	private static final int TEXT_Y = 18;
	private static final int KNOBS_X = 92;
	private static final int KNOBS_Y = 42;
	private static final int CELL = 62;
	private static final PageKnobs.Control<OutputProcessing> THRESHOLD = new PageKnobs.Control<>("limiter_threshold",
			VoieStrip.COPPER, AmpFader.Scale.linear(Limiter.MIN_THRESHOLD, 0),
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
	private final PageKnobs knobs = new PageKnobs();

	/** The page of an Aux or of the Master. */
	LimiterPage(MixerTable table, MixerMeters meters, TableStrip strip) {
		this.table = table;
		this.meters = meters;
		this.strip = strip;
		this.target = PageTarget.output(table, strip);
		knobs.put("threshold", PageKnobs.of(target, THRESHOLD), KNOBS_X, KNOBS_Y, CELL)
				.put("release", PageKnobs.of(target, RELEASE), KNOBS_X + CELL, KNOBS_Y, CELL);
	}

	private Limiter limiter() {
		return target.now().limiter();
	}

	private int reduction() {
		int slot = strip.kind() == TableStrip.Kind.MASTER ? MixerMeters.MASTER_L : MixerMeters.aux(table.slot(strip));
		return Math.round(meters.reductionDb(table.block(strip), slot));
	}

	@Override
	public void add(Consumer<AbstractWidget> sink, int x, int y) {
		sink.accept(new MixerToggle(x + TOGGLE_X, y + ROW_Y, TOGGLE_W,
				PageKnobs.toggle("limiter", "limiter", VoieStrip.COPPER, target.name()), limiter().on(),
				on -> target.change(now -> now.withLimiter(now.limiter().withOn(on)))));
		knobs.add(sink, x, y);
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		Limiter limiter = limiter();
		int reduction = reduction();
		ReductionPane.draw(graphics, x + PANE_X, y + ROW_Y, in -> LevelCurve.limiter(limiter, in), reduction);
		if (limiter.on()) {
			graphics.text(font, MixerText.decibels(-reduction), x + DB_X, y + TEXT_Y, VoieStrip.COPPER, false);
		}
		knobs.draw(graphics, font, x, y);
	}
}
