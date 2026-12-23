package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.network.NetworkPalette;
import com.ravecraft.mod.core.sockets.Channel;
import com.ravecraft.mod.core.sockets.Peer;
import com.ravecraft.mod.core.sockets.RearPlan;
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
import org.jspecify.annotations.Nullable;

/**
 * One socket in the sockets popup, top to bottom: its letter, its jack on the group's plate, its cable hanging to the
 * icon of the device at its end (a dash when it is free), the channel it carries when a sound goes through, and
 * {@code xN} for a chain. A warning triangle takes the letter's place. Its tooltip says the same in words.
 *
 * @param id the device's part of the socket names' keys
 * @param group the socket's group
 * @param index the socket's place on the plate, from the left
 * @param x the group's left edge
 * @param y the group's top
 */
record SocketColumn(String id, RearPlan.Group group, int index, int x, int y) {
	/** The height of a group, from its name to {@code xN}. */
	static final int HEIGHT = 72;
	static final String KEY = "screen.ravecraft.sockets.";
	private static final int LETTER_DY = 11;
	private static final int PLATE_DY = 19;
	private static final int PLATE_H = 17;
	private static final int PAIR_W = 32;
	private static final int SINGLE_W = 17;
	private static final int JACK_DX = 4;
	private static final int JACK_PITCH = 14;
	private static final int JACK_DY = 23;
	private static final int JACK = 9;
	private static final int CABLE_DY = 27;
	private static final int PEER_DY = 44;
	private static final int CHIP_DY = 54;
	private static final int COUNT_DY = 65;
	private static final int PLATE = 0xFF46464C;
	private static final int STEEL = 0xFF5E5E66;
	private static final int HOLE = 0xFF141414;
	private static final int BLACK_CABLE = 0xFF0E0E10;
	private static final int DASH = 0xFF8A8A8A;
	private static final int CHIP = 0xFF2E2E32;
	private static final int TEXT = 0xFFFFFFFF;

	/** The socket's number on its block. */
	int socket() {
		return group.sockets().get(index);
	}

	private boolean paired() {
		return group.sockets().size() > 1;
	}

	/**
	 * A group's name over its plate, whose rim tells what its sockets are: steel in, copper out, white for a splitter's copy, green for
	 * an Aux, turquoise for a Matrix. An Aux's and a Matrix's name take their colour too.
	 */
	static void plate(GuiGraphicsExtractor graphics, Font font, int x, int y, RearPlan.Group group) {
		int w = group.sockets().size() > 1 ? PAIR_W : SINGLE_W;
		int rim = rim(group.kind());
		Component name = Component.translatable(KEY + group.kind().id(), group.number());
		boolean coloured = group.kind() == RearPlan.Kind.AUX || group.kind() == RearPlan.Kind.MATRIX;
		graphics.text(font, name, x + (w - font.width(name) + 1) / 2, y, coloured ? rim : TEXT, true);
		int top = y + PLATE_DY;
		graphics.fill(x, top, x + w, top + PLATE_H, darker(rim));
		graphics.fill(x, top, x + w - 1, top + PLATE_H - 1, rim);
		graphics.fill(x + 1, top + 1, x + w - 1, top + PLATE_H - 1, PLATE);
	}

	/** Steel in, copper out, white for a copy, green for an Aux, turquoise for a Matrix. */
	private static int rim(RearPlan.Kind kind) {
		return switch (kind) {
			case INPUTS, VOIE -> STEEL;
			case OUTPUTS, MASTER, OUTPUT -> SpeakerSprites.COPPER;
			case COPY -> NetworkPalette.COPY_WHITE;
			case AUX -> VoieStrip.GREEN;
			case MATRIX -> VoieStrip.TURQUOISE;
		};
	}

	/**
	 * Draws the socket; just its letter and its jack while {@code line} is null, before the server answers.
	 */
	void draw(GuiGraphicsExtractor graphics, Font font, @Nullable SocketLine line) {
		int left = jackX();
		int jackY = y + JACK_DY;
		graphics.fill(left, jackY, left + JACK, jackY + JACK, color());
		graphics.fill(left + 2, jackY + 2, left + JACK - 2, jackY + JACK - 2, HOLE);
		if (line != null && !line.warnings().isEmpty()) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SpeakerSprites.ALERT, left, y + LETTER_DY - 1,
					SpeakerSprites.ICON, SpeakerSprites.ICON);
		} else if (paired()) {
			centred(graphics, font, Component.translatable(letterKey()), y + LETTER_DY, color());
		}
		if (line == null) {
			return;
		}
		if (line.peer() instanceof Peer.Linked linked) {
			plugged(graphics, font, linked);
		} else {
			graphics.fill(left + 1, y + PEER_DY + 4, left + JACK - 1, y + PEER_DY + 5, DASH);
		}
		if (line.channel() != Channel.NONE) {
			graphics.fill(left, y + CHIP_DY, left + JACK, y + CHIP_DY + JACK, CHIP);
			centred(graphics, font, Component.translatable(KEY + "channel." + lower(line.channel())), y + CHIP_DY + 1,
					SpeakerSprites.COPPER_LIGHT);
		}
	}

	/** The cable out of the jack, the device at its end, and how many are in a row. */
	private void plugged(GuiGraphicsExtractor graphics, Font font, Peer.Linked linked) {
		int color = linked.color() == Segment.NO_COLOR ? BLACK_CABLE : 0xFF000000 | linked.color();
		int cable = jackX() + JACK / 2 - 1;
		graphics.fill(cable, y + CABLE_DY, cable + 1, y + PEER_DY - 1, color);
		graphics.fill(cable + 1, y + CABLE_DY, cable + 2, y + PEER_DY - 1, darker(color));
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SpeakerSprites.peer(linked.kind().id()), jackX(), y + PEER_DY,
				SpeakerSprites.ICON, SpeakerSprites.ICON);
		if (linked.count() > 1) {
			centred(graphics, font, Component.literal("x" + linked.count()), y + COUNT_DY, TEXT);
		}
	}

	/** A short text centred on the jack. */
	private void centred(GuiGraphicsExtractor graphics, Font font, Component text, int textY, int color) {
		graphics.text(font, text, jackX() + (JACK - font.width(text) + 1) / 2, textY, color, false);
	}

	private int jackX() {
		return x + JACK_DX + index * JACK_PITCH;
	}

	/**
	 * Orange for A and left, blue for B and right; a single socket takes its line's colour: green for an Aux, white for a
	 * copy, grey for a splitter's input, which has no line, else copper.
	 */
	private int color() {
		if (!paired()) {
			return switch (group.kind()) {
				case AUX -> VoieStrip.GREEN;
				case COPY -> NetworkPalette.COPY_WHITE;
				case INPUTS -> DASH;
				default -> SpeakerSprites.COPPER;
			};
		}
		return index == 0 ? NetworkPalette.BLUE : NetworkPalette.ORANGE;
	}

	/** An amp's or a processor's channel letter, B (or D) first seen from behind; a player's side otherwise. */
	private String letterKey() {
		boolean lettered = group.kind() == RearPlan.Kind.INPUTS || group.kind() == RearPlan.Kind.OUTPUTS && !"player".equals(id);
		if (lettered) {
			char letter = (char) ('a' + 2 * (group.number() - 1) + (index == 0 ? 1 : 0));
			return KEY + "letter." + letter;
		}
		return KEY + (index == 0 ? "channel.right" : "channel.left");
	}

	private Component name() {
		return Component.translatable(KEY + "socket." + id + "." + socket(), group.number()).withColor(color());
	}

	private static String lower(Channel channel) {
		return channel.name().toLowerCase(Locale.ROOT);
	}

	private static int darker(int color) {
		int r = (color >> 16 & 0xFF) * 7 / 10;
		int g = (color >> 8 & 0xFF) * 7 / 10;
		int b = (color & 0xFF) * 7 / 10;
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	/**
	 * The tooltip of a socket: where its cable leads, the channel it carries, the chain, an amp output's load,
	 * then each warning.
	 *
	 * @param line what the socket carries
	 * @param setting the block's setting, named in the warning of an ignored input
	 * @return the tooltip's lines
	 */
	List<Component> tooltip(SocketLine line, Setting setting) {
		Component name = name();
		List<Component> lines = new ArrayList<>();
		if (!(line.peer() instanceof Peer.Linked linked)) {
			lines.add(Component.translatable(KEY + "socket_line", name, Component.translatable(KEY + "free")));
			return lines;
		}
		lines.add(Component.translatable(KEY + "socket_line", name, Component.translatable(KEY + "peer." + linked.kind().id())));
		if (line.channel() != Channel.NONE) {
			lines.add(Component.translatable(KEY + "carries", Component.translatable(KEY + "channel_name."
					+ lower(line.channel()))).withStyle(ChatFormatting.GRAY));
		}
		if (linked.count() > 1) {
			String chain = linked.mixed() ? "mixed" : linked.kind().id();
			lines.add(Component.translatable(KEY + "chain." + chain, linked.count()).withStyle(ChatFormatting.GRAY));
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
	 * Whether the point is over the socket's column.
	 *
	 * @param mouseX the point's x
	 * @param mouseY the point's y
	 * @return true when the point is inside
	 */
	boolean over(int mouseX, int mouseY) {
		int from = jackX() - (JACK_PITCH - JACK) / 2;
		return mouseX >= from && mouseX < from + JACK_PITCH && mouseY >= y + LETTER_DY && mouseY < y + HEIGHT;
	}
}
