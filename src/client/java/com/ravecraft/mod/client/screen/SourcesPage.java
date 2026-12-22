package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.LevelBars.Level;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.MatrixSettings;
import com.ravecraft.mod.core.mixer.TableStrip;
import java.util.ArrayList;
import java.util.List;

/** The page of a Matrix: how much of the Master and of each Aux of the table it plays. */
final class SourcesPage {
	private static final PageKnobs.Control<MatrixSettings> MASTER = new PageKnobs.Control<>("matrix_master",
			VoieStrip.STEEL, DbStep.SCALE, step -> new Object[] {MixerText.db(step)}, MatrixSettings::masterDb,
			MatrixSettings::withMaster);

	private SourcesPage() {
	}

	/** The page of a Matrix of the table. */
	static DigitalPage of(PageContext from, TableStrip strip) {
		MixerTable table = from.table();
		int matrix = strip.index();
		PageTarget<MatrixSettings> target = new PageTarget<>(() -> table.matrix(matrix),
				now -> table.setMatrix(matrix, now), MixerText.strip(strip));
		List<Level> levels = new ArrayList<>();
		levels.add(level(target, TableStrip.MASTER, MASTER));
		for (int aux = 0; aux < table.auxes(); aux++) {
			levels.add(level(target, new TableStrip(TableStrip.Kind.AUX, aux), aux(aux)));
		}
		return new LevelsPage(from, StripPage.SOURCES, levels);
	}

	private static Level level(PageTarget<MatrixSettings> target, TableStrip source,
			PageKnobs.Control<MatrixSettings> control) {
		return new Level(MixerText.title(source), "A" + (source.index() + 1), control.color(),
				() -> control.get().applyAsInt(target.now()), PageKnobs.of(target, control));
	}

	private static PageKnobs.Control<MatrixSettings> aux(int aux) {
		return new PageKnobs.Control<>("matrix_aux", VoieStrip.GREEN, DbStep.SCALE,
				step -> new Object[] {aux + 1, MixerText.db(step)}, now -> now.auxDb().get(aux),
				(now, step) -> now.withAux(aux, step));
	}
}
