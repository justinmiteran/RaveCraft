package com.ravecraft.mod.client.render;

import com.ravecraft.mod.core.cable.NetworkPalette;
import com.ravecraft.mod.core.cable.NetworkSnapshot;
import com.ravecraft.mod.core.cable.NetworkSummaryText;
import java.util.StringJoiner;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;

/** The summary of the cable system the network tester shows, one line centred above the hotbar. */
final class NetworkViewHud {
	private static final int HUD_ABOVE_BOTTOM = 72;
	private static final int HUD_PADDING = 2;
	private static final int HUD_BACKGROUND = 0x90000000;

	private NetworkViewHud() {
	}

	/**
	 * Draws the summary line on its dark band.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param summary the system's summary
	 */
	static void extract(GuiGraphicsExtractor graphics, Font font, NetworkSnapshot.Summary summary) {
		String line = text(summary);
		int width = font.width(line);
		int left = graphics.guiWidth() / 2 - width / 2;
		int y = graphics.guiHeight() - HUD_ABOVE_BOTTOM;
		graphics.fill(left - HUD_PADDING, y - 1, left + width + HUD_PADDING, y + font.lineHeight, HUD_BACKGROUND);
		graphics.text(font, line, left, y, NetworkPalette.WHITE, false);
	}

	/** The summary line, translated. */
	private static String text(NetworkSnapshot.Summary summary) {
		StringJoiner line = new StringJoiner(NetworkSummaryText.SEPARATOR);
		for (NetworkSummaryText.Part part : NetworkSummaryText.parts(summary)) {
			line.add(part.count().isPresent() ? I18n.get(part.key(), part.count().getAsInt()) : I18n.get(part.key()));
		}
		return line.toString();
	}
}
