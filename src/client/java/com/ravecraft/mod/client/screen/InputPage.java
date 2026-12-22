package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.MixerToggle;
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
	private static final int CURVE_X = 4;
	private static final int ROW_Y = 16;
	private static final int CURVE_W = 130;
	private static final int CURVE_H = 76;
	/** The low cut only takes away: most of the pane is under 0 dB. */
	private static final double BOTTOM_DB = -36;
	private static final double TOP_DB = 12;
	private static final int TOGGLE_X = 142;
	private static final int TOGGLE_W = 62;
	private static final int HZ_X = 210;
	private static final int TEXT_Y = 18;
	private static final int KNOBS_X = 140;
	private static final int KNOBS_Y = 42;
	private static final int PITCH = 48;
	private static final int CELL = 46;
	private static final int SIDES_Y = 54;
	private static final int LEFT_X = 242;
	private static final int RIGHT_X = 271;
	private static final PageKnobs.Control<VoieProcessing> CUT = new PageKnobs.Control<>("cut", VoieStrip.COPPER,
			PageKnobs.log(LogSteps.CUT), step -> new Object[] {MixerText.hz(LogSteps.CUT.value(step))},
			voie -> LogSteps.CUT.step(voie.cutHz()), (voie, step) -> voie.withCutHz(LogSteps.CUT.value(step)));

	private final MixerTable table;
	private final int voie;
	private final PageKnobs knobs = new PageKnobs();
	private final FrequencyCurve<VoieSettings> curve = new FrequencyCurve<>(CURVE_W, CURVE_H, BOTTOM_DB,
			TOP_DB, EqCurve::new);

	/** The page of a voie of the table. */
	InputPage(MixerTable table, int voie) {
		this.table = table;
		this.voie = voie;
		knobs.put("gain", (x, y) -> VoieStrip.gain(table, voie, x, y), KNOBS_X, KNOBS_Y, CELL)
				.put("cut", PageKnobs.of(PageTarget.voie(table, voie), CUT), KNOBS_X + PITCH, KNOBS_Y, CELL)
				.put("balance", (x, y) -> VoieStrip.balance(table, voie, x, y), KNOBS_X + 2 * PITCH, KNOBS_Y, CELL);
	}

	@Override
	public void add(Consumer<AbstractWidget> sink, int x, int y) {
		sink.accept(new MixerToggle(x + TOGGLE_X, y + ROW_Y, TOGGLE_W,
				PageKnobs.toggle("cut", "low_cut", VoieStrip.COPPER, voie + 1), table.voie(voie).lowCut(),
				on -> table.setVoie(voie, table.voie(voie).withLowCut(on))));
		knobs.add(sink, x, y);
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		VoieSettings now = table.voie(voie);
		int hz = now.processing().cutHz();
		VoieSettings cut = VoieSettings.DEFAULT.withLowCut(now.lowCut())
				.withProcessing(VoieProcessing.DEFAULT.withCutHz(hz));
		curve.draw(graphics, cut, x + CURVE_X, y + ROW_Y);
		graphics.text(font, MixerText.hz(hz), x + HZ_X, y + TEXT_Y, VoieStrip.COPPER, false);
		knobs.draw(graphics, font, x, y);
		graphics.text(font, MixerText.text("l"), x + LEFT_X, y + SIDES_Y, VoieStrip.COPPER, false);
		graphics.text(font, MixerText.text("r"), x + RIGHT_X, y + SIDES_Y, VoieStrip.BLUE, false);
	}
}
