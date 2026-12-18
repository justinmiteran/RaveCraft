package com.ravecraft.mod.client.screen;

import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/** The page of the table's effects: the type of its reverb and how much of it comes back. */
final class EffectsPage implements DigitalPage {
	private static final int X = 4;
	private static final int TYPE_Y = 36;
	private static final int TYPE_W = 60;
	private static final int NOTCH_Y = 48;
	private static final int RETURN_X = 76;
	private static final int RETURN_W = 50;

	private final MixerTable table;
	private final PageKnobs knobs = new PageKnobs();

	/** The page of the table. */
	EffectsPage(MixerTable table) {
		this.table = table;
		knobs.put("return", (x, y) -> BusStrip.reverbReturn(table, x, y), RETURN_X, TYPE_Y, RETURN_W);
	}

	@Override
	public void add(Consumer<AbstractWidget> sink, int x, int y) {
		sink.accept(BusStrip.reverbType(table, x + X + (TYPE_W - BusStrip.NOTCH_W) / 2, y + NOTCH_Y));
		knobs.add(sink, x, y);
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		graphics.text(font, MixerText.text("label.rev"), x + X, y + X, VoieStrip.VIOLET, false);
		Component type = BusStrip.reverbName(table.master().reverb());
		graphics.text(font, type, x + X + (TYPE_W - font.width(type) + 1) / 2, y + TYPE_Y, VoieStrip.VIOLET, false);
		knobs.draw(graphics, font, x, y);
	}
}
