package com.ravecraft.mod.client.render;

import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.core.cable.network.NetworkPalette;
import com.ravecraft.mod.core.cable.network.NetworkSummaryText;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.world.cable.NetworkView;
import java.util.Optional;
import java.util.StringJoiner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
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
	 * @param view the system's view
	 */
	static void extract(GuiGraphicsExtractor graphics, Font font, NetworkView view) {
		String line = text(view);
		int width = font.width(line);
		int left = graphics.guiWidth() / 2 - width / 2;
		int y = graphics.guiHeight() - HUD_ABOVE_BOTTOM;
		graphics.fill(left - HUD_PADDING, y - 1, left + width + HUD_PADDING, y + font.lineHeight, HUD_BACKGROUND);
		graphics.text(font, line, left, y, NetworkPalette.WHITE, false);
	}

	/** The summary line, translated, ending with the media player's layout when it is loaded here. */
	private static String text(NetworkView view) {
		StringJoiner line = new StringJoiner(NetworkSummaryText.SEPARATOR);
		for (NetworkSummaryText.Part part : NetworkSummaryText.parts(view.summary())) {
			line.add(part.count().isPresent() ? I18n.get(part.key(), part.count().getAsInt()) : I18n.get(part.key()));
		}
		playerLayout(view).ifPresent(layout -> line.add(I18n.get("hud.ravecraft.network.layout." + layout.id())));
		return line.toString();
	}

	/** The layout of the media player of the system, read from its block entity. */
	private static Optional<ChannelLayout> playerLayout(NetworkView view) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return Optional.empty();
		}
		return view.devices().stream().filter(NetworkView.Entry::player).findFirst()
				.map(entry -> level.getBlockEntity(entry.pos()))
				.filter(SpeakerBlockEntity.class::isInstance)
				.map(be -> ((SpeakerBlockEntity) be).data().settings().layout());
	}
}
