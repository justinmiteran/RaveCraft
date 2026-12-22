package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.function.Consumer;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.navigation.ScreenRectangle;

/**
 * The page of a DCA: a tile for each voie of the table, lit for those it commands.
 *
 * @param table the table
 * @param dca the DCA, from 0
 * @param rebuild makes the screen's controls again
 */
record DcaPage(MixerTable table, int dca, Runnable rebuild) implements DigitalPage {
	private static final int X = 6;
	private static final int Y = 22;
	private static final int W = 50;
	private static final int H = 46;
	private static final int PITCH_X = 52;
	private static final int PITCH_Y = 50;
	private static final int PER_ROW = 8;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int OUT = 0xFF82828C;
	private static final int NO = 0xFF5A5A60;

	@Override
	public void add(Consumer<AbstractWidget> sink, int x, int y) {
		for (int voie = 0; voie < table.voies(); voie++) {
			sink.accept(voie(voie, new ScreenRectangle(x + X + voie % PER_ROW * PITCH_X, y + Y + voie / PER_ROW * PITCH_Y,
					W, H)));
		}
	}

	private ScreenTile voie(int voie, ScreenRectangle at) {
		boolean in = table.voie(voie).processing().inDca(dca);
		ScreenTile.Look look = new ScreenTile.Look(MixerText.text("voie", voie + 1), in ? WHITE : OUT, true,
				MixerText.text(in ? "label.yes" : "label.no"), in ? VoieStrip.COPPER : NO);
		return new ScreenTile(at, look, in, MixerText.tip("dca_voie", new Object[] {voie + 1, MixerText.onOff(in)}, dca + 1),
				() -> {
					VoieSettings now = table.voie(voie);
					table.setVoie(voie, now.withProcessing(now.processing().withDca(dca, !in)));
					rebuild.run();
				});
	}
}
