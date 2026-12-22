package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.core.controls.SliderScale;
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
	/** The light and word that tell whether the gate is open. */
	private static final int STATE_X = 239;
	private static final int STATE_Y = 38;
	private static final int LIGHT = 12;
	private static final int WORD_X = 18;
	private static final int CLOSED = 0xFF96969E;
	private static final PageKnobs.Control<VoieProcessing> THRESHOLD = new PageKnobs.Control<>("gate_threshold",
			VoieStrip.COPPER, SliderScale.steps(Gate.MIN_THRESHOLD, 0), step -> new Object[] {MixerText.decibels(step)},
			voie -> voie.gate().thresholdDb(), (voie, step) -> voie.withGate(voie.gate().withThreshold(step)));
	private static final PageKnobs.Control<VoieProcessing> DEPTH = new PageKnobs.Control<>("gate_depth", VoieStrip.COPPER,
			SliderScale.steps(0, Gate.MAX_DEPTH), step -> new Object[] {MixerText.decibels(-step)},
			voie -> voie.gate().depthDb(), (voie, step) -> voie.withGate(voie.gate().withDepth(step)));

	private final MixerTable table;
	private final MixerMeters meters;
	private final int voie;
	private final PageTarget<VoieProcessing> target;
	private final WheelRow wheels = new WheelRow();

	/** The page of a voie of the table. */
	GatePage(MixerTable table, MixerMeters meters, int voie) {
		this.table = table;
		this.meters = meters;
		this.voie = voie;
		this.target = PageTarget.voie(table, voie);
		wheels.put("threshold", target, THRESHOLD, now -> MixerText.decibels(now.gate().thresholdDb()))
				.put("depth", target, DEPTH, now -> MixerText.decibels(-now.gate().depthDb()))
				.toggle(PageKnobs.toggle("gate", "gate", VoieStrip.COPPER, target.name()), gate().on(),
						on -> target.change(now -> now.withGate(now.gate().withOn(on))));
	}

	private Gate gate() {
		return target.now().gate();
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
		Gate gate = gate();
		CurvePane.levels(graphics, font, x, y, in -> LevelCurve.gate(gate, in));
		if (gate.on()) {
			TableStrip strip = new TableStrip(TableStrip.Kind.VOIE, voie);
			boolean open = meters.open(table.block(strip), table.slot(strip));
			int color = open ? VoieStrip.GREEN : CLOSED;
			int left = x + STATE_X;
			int top = y + STATE_Y;
			graphics.fill(left, top, left + LIGHT, top + LIGHT, color);
			graphics.text(font, MixerText.text(open ? "open" : "closed"), left + WORD_X, top + 2, color, false);
		}
		wheels.draw(graphics, font, x, y);
	}
}
