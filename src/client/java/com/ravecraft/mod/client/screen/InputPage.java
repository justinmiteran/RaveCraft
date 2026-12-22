package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.core.mixer.EqCurve;
import com.ravecraft.mod.core.mixer.LogSteps;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

/** The page of a voie's input: its gain, its low cut and the curve of it, its balance. */
final class InputPage implements DigitalPage {
	/** The low cut only takes away: most of the pane is under 0 dB. */
	private static final double BOTTOM_DB = -36;
	private static final double TOP_DB = 12;
	private static final PageKnobs.Control<VoieProcessing> CUT = new PageKnobs.Control<>("cut", VoieStrip.COPPER,
			PageKnobs.log(LogSteps.CUT), step -> new Object[] {MixerText.hz(LogSteps.CUT.value(step))},
			voie -> LogSteps.CUT.step(voie.cutHz()), (voie, step) -> voie.withCutHz(LogSteps.CUT.value(step)));

	private final MixerTable table;
	private final int voie;
	private final WheelRow wheels = new WheelRow();
	private final FrequencyCurve<VoieSettings> curve = new FrequencyCurve<>(DigitalLayout.GLASS_W,
			DigitalLayout.GLASS_H, BOTTOM_DB, TOP_DB, EqCurve::new);

	/** The page of a voie of the table. */
	InputPage(MixerTable table, int voie) {
		this.table = table;
		this.voie = voie;
		wheels.put(MixerText.text("label.gain"), VoieStrip.COPPER, () -> MixerText.decibels(table.voie(voie).gainDb()),
						(x, y) -> VoieStrip.gain(table, voie, x, y))
				.put("cut", PageTarget.voie(table, voie), CUT, now -> MixerText.hz(now.cutHz()))
				.put(MixerText.text("label.balance"), VoieStrip.STEEL, () -> MixerText.balance(table.voie(voie).balance()),
						(x, y) -> VoieStrip.balance(table, voie, x, y))
				.toggle(PageKnobs.toggle("cut", "low_cut", VoieStrip.COPPER, voie + 1), table.voie(voie).lowCut(),
						on -> table.setVoie(voie, table.voie(voie).withLowCut(on)));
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
		VoieSettings now = table.voie(voie);
		VoieSettings cut = VoieSettings.DEFAULT.withLowCut(now.lowCut())
				.withProcessing(VoieProcessing.DEFAULT.withCutHz(now.processing().cutHz()));
		curve.draw(graphics, cut, x + DigitalLayout.GLASS_X, y + DigitalLayout.GLASS_Y);
		wheels.draw(graphics, font, x, y);
	}
}
