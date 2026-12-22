package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/**
 * The page of a DCA: the voies it commands.
 *
 * @param table the table
 * @param dca the DCA, from 0
 */
record DcaPage(MixerTable table, int dca) implements DigitalPage {
	private static final int X = 4;
	private static final int TITLE_Y = 4;
	private static final int LABEL_Y = 22;
	private static final int VOIES_Y = 38;
	private static final int W = 32;
	private static final int H = 18;
	private static final int PITCH_X = 34;
	private static final int PITCH_Y = 22;
	private static final int PER_ROW = 8;

	@Override
	public void add(Consumer<AbstractWidget> sink, int x, int y) {
		for (int voie = 0; voie < table.voies(); voie++) {
			MixerToggle toggle = voie(voie, x + X + voie % PER_ROW * PITCH_X, y + VOIES_Y + voie / PER_ROW * PITCH_Y);
			toggle.setHeight(H);
			sink.accept(toggle);
		}
	}

	private MixerToggle voie(int voie, int x, int y) {
		Component number = Component.literal(Integer.toString(voie + 1));
		MixerToggle.Look look = new MixerToggle.Look(number, number, VoieStrip.COPPER,
				in -> MixerText.tip("dca_voie", new Object[] {voie + 1, MixerText.onOff(in)}, dca + 1));
		return new MixerToggle(x, y, W, look, table.voie(voie).processing().inDca(dca), in -> {
			VoieSettings now = table.voie(voie);
			table.setVoie(voie, now.withProcessing(now.processing().withDca(dca, in)));
		});
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		graphics.text(font, "DCA " + (dca + 1), x + X, y + TITLE_Y, VoieStrip.STEEL, false);
		graphics.text(font, MixerText.text("label.dca_voies"), x + X, y + LABEL_Y, VoieStrip.STEEL, false);
	}
}
