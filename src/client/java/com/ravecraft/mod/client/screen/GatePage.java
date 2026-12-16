package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.client.screen.widget.AmpFader;
import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.core.mixer.Gate;
import com.ravecraft.mod.core.mixer.LevelCurve;
import com.ravecraft.mod.core.mixer.TableStrip;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

/** The page of a voie's gate: its curve, its settings, and whether it is open now. */
final class GatePage implements DigitalPage {
	private static final int CURVE_X = 4;
	private static final int ROW_Y = 16;
	private static final int CURVE = 76;
	private static final int TOGGLE_X = 92;
	private static final int TOGGLE_W = 50;
	private static final int STATE_X = 150;
	private static final int TEXT_Y = 18;
	private static final int KNOBS_X = 88;
	private static final int KNOBS_Y = 42;
	private static final int CELL = 66;
	private static final int CLOSED = 0xFF96969E;
	private static final PageKnobs.Control<VoieProcessing> THRESHOLD = new PageKnobs.Control<>("gate_threshold",
			VoieStrip.COPPER, AmpFader.Scale.linear(Gate.MIN_THRESHOLD, 0), step -> new Object[] {MixerText.decibels(step)},
			voie -> voie.gate().thresholdDb(), (voie, step) -> voie.withGate(voie.gate().withThreshold(step)));
	private static final PageKnobs.Control<VoieProcessing> DEPTH = new PageKnobs.Control<>("gate_depth", VoieStrip.COPPER,
			AmpFader.Scale.linear(0, Gate.MAX_DEPTH), step -> new Object[] {MixerText.decibels(-step)},
			voie -> voie.gate().depthDb(), (voie, step) -> voie.withGate(voie.gate().withDepth(step)));

	private final MixerTable table;
	private final MixerMeters meters;
	private final int voie;
	private final PageTarget<VoieProcessing> target;
	private final PageKnobs knobs = new PageKnobs();

	/** The page of a voie of the table. */
	GatePage(MixerTable table, MixerMeters meters, int voie) {
		this.table = table;
		this.meters = meters;
		this.voie = voie;
		this.target = PageTarget.voie(table, voie);
		knobs.put("threshold", PageKnobs.of(target, THRESHOLD), KNOBS_X, KNOBS_Y, CELL)
				.put("depth", PageKnobs.of(target, DEPTH), KNOBS_X + CELL, KNOBS_Y, CELL);
	}

	private Gate gate() {
		return target.now().gate();
	}

	@Override
	public void add(Consumer<AbstractWidget> sink, int x, int y) {
		sink.accept(new MixerToggle(x + TOGGLE_X, y + ROW_Y, TOGGLE_W,
				PageKnobs.toggle("gate", "gate", VoieStrip.COPPER, target.name()), gate().on(),
				on -> target.change(now -> now.withGate(now.gate().withOn(on)))));
		knobs.add(sink, x, y);
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		Gate gate = gate();
		CurvePane.levels(graphics, x + CURVE_X, y + ROW_Y, CURVE, in -> LevelCurve.gate(gate, in));
		if (gate.on()) {
			TableStrip strip = new TableStrip(TableStrip.Kind.VOIE, voie);
			boolean open = meters.open(table.block(strip), table.slot(strip));
			graphics.text(font, MixerText.text(open ? "open" : "closed"), x + STATE_X, y + TEXT_Y,
					open ? VoieStrip.GREEN : CLOSED, false);
		}
		knobs.draw(graphics, font, x, y);
	}
}
