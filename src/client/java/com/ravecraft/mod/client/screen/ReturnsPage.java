package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.TableStrip;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

/** The page of how much of each effect of the table an Aux plays. */
final class ReturnsPage implements DigitalPage {
	private static final int ONE_Y = 38;
	private static final int FIRST_Y = 26;
	private static final int SECOND_Y = 60;

	private final PageKnobs knobs = new PageKnobs();

	/** The page of an Aux of the table. */
	ReturnsPage(MixerTable table, TableStrip strip) {
		int aux = strip.index();
		PageTarget<AuxSettings> target = new PageTarget<>(() -> table.aux(aux), now -> table.setAux(aux, now),
				MixerText.strip(strip));
		new EffectRow(EffectRow.pitch(table.effects()), ONE_Y, FIRST_Y, SECOND_Y).put(knobs, table.effects(),
				effect -> PageKnobs.of(target, EffectRow.level("effect_aux", effect, AuxSettings::effectDb,
						(now, db) -> now.withEffect(effect, db))));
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
