package com.ravecraft.mod.client.screen;

import static com.ravecraft.mod.client.screen.MixerLayout.STRIP_W;

import com.ravecraft.mod.client.screen.widget.AmpPanel;
import com.ravecraft.mod.core.mixer.EffectKind;
import com.ravecraft.mod.core.mixer.EffectSettings;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

/** The strip of an effect in the digital mixer's window: its name, its kind, and the fader of its return. */
final class EffectStrip {
	private static final int NAME_Y = 3;
	private static final int KIND_Y = 14;
	/** The level's top, from the strip's bottom. */
	private static final int LEVEL_UP = 11;
	private static final int TEXT = 0xFFFFFFFF;
	private static final int KIND = 0xFFD0D0D0;
	/** From this effect on, its number has two digits and its name a shorter word. */
	private static final int LONG_FROM = 9;

	private EffectStrip() {
	}

	/**
	 * Adds the fader of an effect's strip: how much of it goes into the Master.
	 *
	 * @param sink adds a widget to the screen
	 * @param table the table
	 * @param effect the effect, across the table
	 * @param at where the strip is
	 */
	static void add(Consumer<AbstractWidget> sink, MixerTable table, int effect, Place at) {
		sink.accept(BusStrip.lone(at, table.effect(effect).returnDb(),
				db -> MixerText.lines("effect_return", new Object[] {effect + 1, MixerText.db(db)}),
				db -> table.setEffect(effect, table.effect(effect).withReturn(db))));
	}

	/**
	 * Draws an effect's strip: its panel, name, kind and level. The mixer does not measure an effect: it has no meter.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param table the table
	 * @param effect the effect, across the table
	 * @param at where the strip is
	 */
	static void draw(GuiGraphicsExtractor graphics, Font font, MixerTable table, int effect, Place at) {
		AmpPanel.recessed(graphics, at.x(), at.y(), STRIP_W, at.h());
		EffectSettings now = table.effect(effect);
		String name = MixerText.text(effect < LONG_FROM ? "label.effect" : "label.effect_long", effect + 1).getString();
		String kind = MixerText.text(now.kind() == EffectKind.REVERB ? "label.reverb_short" : "label.delay").getString();
		VoieStrip.centred(graphics, font, name, at.x(), at.y() + NAME_Y, VoieStrip.VIOLET);
		VoieStrip.centred(graphics, font, kind, at.x(), at.y() + KIND_Y, KIND);
		VoieStrip.centred(graphics, font, MixerText.shortDb(now.returnDb()), at.x(), at.y() + at.h() - LEVEL_UP, TEXT);
	}
}
