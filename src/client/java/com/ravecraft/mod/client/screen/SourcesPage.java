package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.AmpFader;
import com.ravecraft.mod.core.mixer.MatrixSettings;
import com.ravecraft.mod.core.mixer.TableStrip;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/** The page of a Matrix: how much of the Master and of each Aux of the table it plays. */
final class SourcesPage implements DigitalPage {
	private static final int Y = 38;
	private static final int MASTER_X = 20;
	private static final int CELL = 60;
	/** Past this many Aux, the knobs close up to fit the panel. */
	private static final int WIDE = 3;
	private static final int CLOSE_MASTER_X = 2;
	private static final int CLOSE_MASTER_W = 44;
	private static final int CLOSE_CELL = 31;
	private static final PageKnobs.Control<MatrixSettings> MASTER = new PageKnobs.Control<>("matrix_master",
			VoieStrip.STEEL, AmpFader.Scale.DB, step -> new Object[] {MixerText.db(step)}, MatrixSettings::masterDb,
			MatrixSettings::withMaster);

	private final PageKnobs knobs = new PageKnobs();

	/** The page of a Matrix of the table. */
	SourcesPage(MixerTable table, TableStrip strip) {
		int matrix = strip.index();
		PageTarget<MatrixSettings> target = new PageTarget<>(() -> table.matrix(matrix),
				now -> table.setMatrix(matrix, now), MixerText.strip(strip));
		boolean wide = table.auxes() <= WIDE;
		int masterX = wide ? MASTER_X : CLOSE_MASTER_X;
		int masterW = wide ? CELL : CLOSE_MASTER_W;
		int cell = wide ? CELL : CLOSE_CELL;
		knobs.put(MixerText.title(TableStrip.MASTER), PageKnobs.of(target, MASTER), masterX, Y, masterW);
		for (int aux = 0; aux < table.auxes(); aux++) {
			Component name = MixerText.title(new TableStrip(TableStrip.Kind.AUX, aux));
			knobs.put(name, PageKnobs.of(target, aux(aux)), masterX + masterW + aux * cell, Y, cell);
		}
	}

	private static PageKnobs.Control<MatrixSettings> aux(int aux) {
		return new PageKnobs.Control<>("matrix_aux", VoieStrip.GREEN, AmpFader.Scale.DB,
				step -> new Object[] {aux + 1, MixerText.db(step)}, now -> now.auxDb().get(aux),
				(now, step) -> now.withAux(aux, step));
	}

	@Override
	public void add(Consumer<AbstractWidget> sink, int x, int y) {
		knobs.add(sink, x, y);
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		knobs.draw(graphics, font, x, y);
	}
}
