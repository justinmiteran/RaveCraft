package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.LevelBars.Level;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.TableStrip;
import java.util.List;
import java.util.stream.IntStream;

/** The page of how much of each effect of the table an Aux plays. */
final class ReturnsPage {
	private ReturnsPage() {
	}

	/** The page of an Aux of the table. */
	static DigitalPage of(PageContext from, TableStrip strip) {
		MixerTable table = from.table();
		int aux = strip.index();
		PageTarget<AuxSettings> target = new PageTarget<>(() -> table.aux(aux), now -> table.setAux(aux, now),
				MixerText.strip(strip));
		List<Level> levels = IntStream.range(0, table.effects()).mapToObj(effect -> level(target, effect,
				PageKnobs.effect("effect_aux", effect, AuxSettings::effectDb, (now, db) -> now.withEffect(effect, db))))
				.toList();
		return new LevelsPage(from, StripPage.RETURNS, levels);
	}

	/** How much of an effect a strip sends or plays. */
	static <T> Level level(PageTarget<T> target, int effect, PageKnobs.Control<T> control) {
		return new Level(MixerText.text("label.effect", effect + 1), "E" + (effect + 1), control.color(),
				() -> control.get().applyAsInt(target.now()), PageKnobs.of(target, control));
	}
}
