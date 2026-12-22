package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/** The page of a voie's sends: one per Aux of the table, then one per effect. */
final class SendsPage implements DigitalPage {
	private static final int AUX_Y = 18;
	private static final int ONE_Y = 58;
	private static final int FIRST_Y = 44;
	private static final int SECOND_Y = 70;

	private final PageKnobs knobs = new PageKnobs();

	/** The page of a voie of the table. */
	SendsPage(MixerTable table, int voie) {
		int pitch = EffectRow.pitch(Math.max(table.auxes(), table.effects()));
		for (int i = 0; i < table.auxes(); i++) {
			int aux = i;
			knobs.put(Component.literal("Aux " + (aux + 1)), (x, y) -> VoieStrip.send(table, voie, aux, x, y),
					EffectRow.X + aux * pitch, AUX_Y, pitch);
		}
		PageTarget<VoieSettings> target = new PageTarget<>(() -> table.voie(voie), now -> table.setVoie(voie, now),
				voie + 1);
		new EffectRow(pitch, ONE_Y, FIRST_Y, SECOND_Y).put(knobs, table.effects(),
				effect -> PageKnobs.of(target, EffectRow.level("effect_send", effect, VoieSettings::effectDb,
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
