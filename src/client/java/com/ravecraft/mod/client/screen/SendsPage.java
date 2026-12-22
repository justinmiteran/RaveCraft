package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.LevelBars.Level;
import com.ravecraft.mod.core.mixer.TableStrip;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.ArrayList;
import java.util.List;

/** The page of a voie's sends: one per Aux of the table, then one per effect. */
final class SendsPage {
	private SendsPage() {
	}

	/** The page of a voie of the table. */
	static DigitalPage of(PageContext from, TableStrip strip) {
		MixerTable table = from.table();
		int voie = strip.index();
		List<Level> levels = new ArrayList<>();
		for (int i = 0; i < table.auxes(); i++) {
			int aux = i;
			levels.add(new Level(MixerText.title(new TableStrip(TableStrip.Kind.AUX, aux)), "A" + (aux + 1),
					VoieStrip.GREEN, () -> table.voie(voie).sends().get(aux),
					(x, y) -> VoieStrip.send(table, voie, aux, x, y)));
		}
		PageTarget<VoieSettings> target = new PageTarget<>(() -> table.voie(voie), now -> table.setVoie(voie, now),
				voie + 1);
		for (int i = 0; i < table.effects(); i++) {
			int effect = i;
			levels.add(ReturnsPage.level(target, effect, PageKnobs.effect("effect_send", effect, VoieSettings::effectDb,
					(now, db) -> now.withEffect(effect, db))));
		}
		return new LevelsPage(from, StripPage.SENDS, levels);
	}
}
