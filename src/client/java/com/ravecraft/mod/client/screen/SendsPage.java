package com.ravecraft.mod.client.screen;

import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/** The page of a voie's sends: one per Aux of the table, then the reverb's. */
final class SendsPage implements DigitalPage {
	private static final int X = 10;
	private static final int AUX_Y = 18;
	private static final int REV_Y = 58;
	private static final int PITCH = 46;
	/** Past this many Aux, they close up to fit the panel. */
	private static final int WIDE = 6;
	private static final int CLOSE_PITCH = 35;

	private final PageKnobs knobs = new PageKnobs();

	/** The page of a voie of the table. */
	SendsPage(MixerTable table, int voie) {
		int pitch = table.auxes() > WIDE ? CLOSE_PITCH : PITCH;
		for (int i = 0; i < table.auxes(); i++) {
			int aux = i;
			knobs.put(Component.literal("Aux " + (aux + 1)), (x, y) -> VoieStrip.send(table, voie, aux, x, y),
					X + aux * pitch, AUX_Y, pitch);
		}
		knobs.put("rev", (x, y) -> VoieStrip.rev(table, voie, x, y), X, REV_Y, PITCH);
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
