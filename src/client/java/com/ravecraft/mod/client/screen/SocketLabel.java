package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.sockets.Channel;
import com.ravecraft.mod.core.sockets.Compass;
import com.ravecraft.mod.core.sockets.Peer;
import com.ravecraft.mod.core.sockets.Setting;
import com.ravecraft.mod.core.sockets.SocketLine;
import com.ravecraft.mod.core.sockets.SocketWarning;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/**
 * The label of one socket in the sockets popup: a LED and the socket's name, then a row of icons (the device at the
 * far end, {@code xN} for a chain, the channel chip, a warning triangle). Its tooltip says the same in words.
 */
final class SocketLabel {
	/** The label's size. */
	static final int WIDTH = 72;
	static final int HEIGHT = 21;
	static final String KEY = "screen.ravecraft.sockets.";
	private static final int ICONS_DY = 11;
	private static final int NAME_DX = 8;
	private static final int GAP = 2;
	private static final int DASH = 0xFF8A8A8A;
	private static final int CHIP = 0xFF2E2E32;
	private static final int TEXT = 0xFFFFFFFF;

	private SocketLabel() {
	}

	/**
	 * Draws the label with its top-left at {@code (x, y)}.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param x the label's left
	 * @param y the label's top
	 * @param name the socket's name, in its colour
	 * @param line what the socket carries
	 */
	static void draw(GuiGraphicsExtractor graphics, Font font, int x, int y, Component name, SocketLine line) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, line.lit() ? SpeakerSprites.LED_ON : SpeakerSprites.LED_OFF,
				x, y + 1, 5, 5);
		graphics.text(font, name, x + NAME_DX, y, TEXT, true);
		int ix = x;
		int iy = y + ICONS_DY;
		if (!(line.peer() instanceof Peer.Linked linked)) {
			graphics.fill(ix + 1, iy + 4, ix + 8, iy + 5, DASH);
			return;
		}
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SpeakerSprites.peer(linked.kind().id()), ix, iy,
				SpeakerSprites.ICON, SpeakerSprites.ICON);
		ix += SpeakerSprites.ICON + GAP;
		if (linked.count() > 1) {
			String count = "x" + linked.count();
			graphics.text(font, count, ix, iy + 1, TEXT, true);
			ix += font.width(count) + GAP;
		}
		if (line.channel() != Channel.NONE) {
			ix = chip(graphics, font, ix, iy, line.channel()) + GAP;
		}
		if (!line.warnings().isEmpty()) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SpeakerSprites.ALERT, ix, iy, SpeakerSprites.ICON,
					SpeakerSprites.ICON);
		}
	}

	/** The channel chip, {@code G}, {@code D} or {@code M} on a dark square; returns its right edge. */
	private static int chip(GuiGraphicsExtractor graphics, Font font, int x, int y, Channel channel) {
		Component letter = Component.translatable(KEY + "channel." + channel.name().toLowerCase(Locale.ROOT));
		int w = Math.max(SpeakerSprites.ICON, font.width(letter) + 3);
		graphics.fill(x, y, x + w, y + SpeakerSprites.ICON, CHIP);
		graphics.text(font, letter, x + (w - font.width(letter) + 1) / 2, y + 1, SpeakerSprites.COPPER_LIGHT, false);
		return x + w;
	}

	/**
	 * The tooltip of a socket: where its cable leads, how long it is and which way, the chain, an amp output's load,
	 * then each warning.
	 *
	 * @param name the socket's name
	 * @param line what the socket carries
	 * @param setting the block's setting, named in the warning of an ignored input
	 * @return the tooltip's lines
	 */
	static List<Component> tooltip(Component name, SocketLine line, Setting setting) {
		List<Component> lines = new ArrayList<>();
		if (!(line.peer() instanceof Peer.Linked linked)) {
			lines.add(Component.translatable(KEY + "socket_line", name, Component.translatable(KEY + "free")));
			return lines;
		}
		lines.add(Component.translatable(KEY + "socket_line", name, Component.translatable(KEY + "peer." + linked.kind().id())));
		Component length = Component.translatable("hud.ravecraft.network.length", linked.lengthBlocks());
		if (linked.direction() != Compass.VERTICAL) {
			length = Component.empty().append(length).append(", ").append(Component.translatable(KEY + "toward",
					Component.translatable(KEY + "compass." + linked.direction().id())));
		}
		lines.add(length.copy().withStyle(ChatFormatting.GRAY));
		if (linked.count() > 1) {
			lines.add(Component.translatable(KEY + "chain", linked.count()).withStyle(ChatFormatting.GRAY));
		}
		ChannelLoad load = line.load();
		if (!load.equals(ChannelLoad.NONE)) {
			lines.add(Component.translatable(KEY + "load", Math.round(load.demandWatts()),
					Math.round(load.availableWatts())).withStyle(ChatFormatting.GRAY));
		}
		for (SocketWarning warning : line.warnings()) {
			lines.add(Component.translatable(KEY + "warning." + warning.id(),
					Component.translatable(KEY + "setting." + setting.id())).withColor(SpeakerSprites.WARNING));
		}
		return lines;
	}

	/**
	 * Whether the point is over a label at {@code (x, y)}.
	 *
	 * @param x the label's left
	 * @param y the label's top
	 * @param mouseX the point's x
	 * @param mouseY the point's y
	 * @return true when the point is inside
	 */
	static boolean over(int x, int y, int mouseX, int mouseY) {
		return mouseX >= x && mouseX < x + WIDTH && mouseY >= y && mouseY < y + HEIGHT;
	}

}
