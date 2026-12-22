package com.ravecraft.mod.client.screen.widget;

import com.ravecraft.mod.core.amp.AmpMeter;
import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.amp.LoadGauge;
import com.ravecraft.mod.core.cable.network.NetworkPalette;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/**
 * The painted parts of the amplifier's screen: its recessed panels, a channel's meter and load gauge, and the routing
 * diagram.
 */
public final class AmpPanel {
	/** A channel strip's width. */
	public static final int CHANNEL_W = 44;
	/** Where the fader sits in a channel strip, below the letter. */
	public static final int FADER_DY = 12;
	/** The fader's height. */
	public static final int FADER_H = 62;
	/** Where the gain text is centred in a channel strip. */
	public static final int GAIN_CENTRE = 14;
	/** The routing diagram's width. */
	public static final int ROUTING_W = 58;
	private static final int PANEL = 0xFF2E2E32;
	private static final int SHADOW = 0xFF373737;
	private static final int LIGHT = 0xFFFFFFFF;
	private static final int SEGMENTS = 20;
	private static final int SEGMENT_PITCH = 3;
	private static final int METER_W = 6;
	private static final int METER_DX = 20;
	private static final int LED_DX = 24;
	private static final int LED = 5;
	private static final int LABEL_DY = 81;
	private static final int YELLOW_FROM = 17;
	private static final int RED_FROM = 19;
	private static final int[] LIT = {0xFF5AE05A, 0xFFF0D040, 0xFFF04030};
	private static final int[] DARK = {0xFF1E3A1E, 0xFF3C361A, 0xFF3C1A18};
	private static final int WIRE_OFF = 0xFF6E6E6E;
	private static final int JACK = 0xFF141414;
	private static final int ROW_A = 4;
	private static final int ROW_B = 18;
	private static final int WIRE_IN = 8;

	private AmpPanel() {
	}

	/**
	 * What a channel strip shows.
	 *
	 * @param channel 0 for A, 1 for B
	 * @param fed whether the channel carries a signal
	 * @param gain the channel's gain
	 * @param gainText the gain, as text
	 * @param load the channel's load, which scales the meter
	 * @param level the peak of the music the channel amplifies, from 0 to 1
	 */
	public record Strip(int channel, boolean fed, int gain, Component gainText, ChannelLoad load, float level) {
	}

	/**
	 * A dark panel sunk into the window, like the player's band: shadow on the top-left edges, light on the others.
	 *
	 * @param graphics where to draw
	 * @param x the left edge
	 * @param y the top
	 * @param w the width
	 * @param h the height
	 */
	public static void recessed(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
		graphics.fill(x, y, x + w, y + h, PANEL);
		graphics.fill(x, y, x + w, y + 1, SHADOW);
		graphics.fill(x, y, x + 1, y + h, SHADOW);
		graphics.fill(x, y + h - 1, x + w, y + h, LIGHT);
		graphics.fill(x + w - 1, y + 1, x + w, y + h, LIGHT);
	}

	/**
	 * A channel strip's letter, LED, level meter and gain, the fader aside. The meter follows the music, as {@link AmpMeter}
	 * says.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param x the strip's left edge
	 * @param y the strip's top
	 * @param strip the channel and what it shows
	 */
	public static void channel(GuiGraphicsExtractor graphics, Font font, int x, int y, Strip strip) {
		int channel = strip.channel();
		boolean fed = strip.fed();
		Component gainText = strip.gainText();
		graphics.text(font, channel == 0 ? "A" : "B", x, y, channel == 0 ? NetworkPalette.ORANGE : NetworkPalette.BLUE,
				true);
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, fed ? SpeakerSprites.LED_ON : SpeakerSprites.LED_OFF,
				x + LED_DX, y + 1, LED, LED);
		meter(graphics, x + METER_DX, y + FADER_DY + FADER_H, AmpMeter.litSegments(strip.load(), strip.gain(), fed,
				strip.level(), SEGMENTS, RED_FROM));
		int centre = x + GAIN_CENTRE;
		graphics.text(font, gainText, centre - font.width(gainText) / 2, y + LABEL_DY, SpeakerSprites.TEXT, true);
	}

	/**
	 * The warning mark of a channel that tripped; nothing otherwise.
	 *
	 * @param graphics where to draw
	 * @param x the mark's left edge
	 * @param y the mark's top
	 * @param load the channel's load
	 * @return whether the mark is drawn
	 */
	public static boolean protection(GuiGraphicsExtractor graphics, int x, int y, ChannelLoad load) {
		boolean tripped = LoadGauge.shown(load) && LoadGauge.of(load) == LoadGauge.PROTECTED;
		if (tripped) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SpeakerSprites.ALERT, x, y, SpeakerSprites.ICON,
					SpeakerSprites.ICON);
		}
		return tripped;
	}

	/**
	 * A channel's load for its fader's tooltip, {@code "Load: 320 / 400 W"}: green within the channel's power, orange
	 * up to the trip level, red beyond, and the protection text once the channel tripped.
	 *
	 * @param load the channel's load
	 * @return the line, or nothing when the channel shows no load
	 */
	public static List<Component> loadLine(ChannelLoad load) {
		if (!LoadGauge.shown(load)) {
			return List.of();
		}
		LoadGauge gauge = LoadGauge.of(load);
		Component text = gauge == LoadGauge.PROTECTED
				? Component.translatable("screen.ravecraft.amplifier.protection")
				: Component.translatable("screen.ravecraft.sockets.load", Math.round(load.demandWatts()),
						Math.round(load.availableWatts()));
		int color = switch (gauge) {
			case GOOD -> LIT[0];
			case HOT -> SpeakerSprites.WARNING;
			case OVER, PROTECTED -> LIT[2];
		};
		return List.of(text.copy().withColor(color));
	}

	private static void meter(GuiGraphicsExtractor graphics, int x, int bottom, int lit) {
		meter(graphics, x, bottom, SEGMENTS, lit);
	}

	/**
	 * A level meter of 3 px segments from the bottom up: green, then yellow for the last three and red for the top one.
	 *
	 * @param graphics where to draw
	 * @param x the left edge
	 * @param bottom the bottom edge
	 * @param segments the segments
	 * @param lit how many are lit
	 */
	public static void meter(GuiGraphicsExtractor graphics, int x, int bottom, int segments, int lit) {
		for (int i = 0; i < segments; i++) {
			int zone = i >= segments - (SEGMENTS - RED_FROM) ? 2 : i >= segments - (SEGMENTS - YELLOW_FROM) ? 1 : 0;
			int top = bottom - (i + 1) * SEGMENT_PITCH + 1;
			graphics.fill(x, top, x + METER_W, top + SEGMENT_PITCH - 1, i < lit ? LIT[zone] : DARK[zone]);
		}
	}

	/**
	 * A word in its side's colour, as the socket chart has it: orange for the left or channel A, blue for the right or
	 * channel B.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param text the word
	 * @param x the left edge
	 * @param y the top
	 * @param left whether it is the left side
	 */
	public static void side(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, boolean left) {
		graphics.text(font, text, x, y, left ? NetworkPalette.ORANGE : NetworkPalette.BLUE, false);
	}

	/**
	 * Inputs A and B on the left, outputs A and B on the right, and copper wires where the mode sends the signal.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param x the left edge
	 * @param y the top
	 * @param mode the mode to show
	 */
	public static void routing(GuiGraphicsExtractor graphics, Font font, int x, int y, AmpMode mode) {
		int ya = y + ROW_A;
		int yb = y + ROW_B;
		int l = x + WIRE_IN;
		int r = x + ROUTING_W - WIRE_IN;
		for (int side : new int[] {x, x + ROUTING_W - 5}) {
			graphics.text(font, "A", side, ya - 3, NetworkPalette.ORANGE, true);
			graphics.text(font, "B", side, yb - 3, NetworkPalette.BLUE, true);
		}
		wire(graphics, l, r, ya, true);
		int mid = (l + r) / 2;
		switch (mode) {
			case STEREO -> wire(graphics, l, r, yb, true);
			case PARALLEL -> {
				graphics.fill(mid, ya, mid + 1, yb + 1, SpeakerSprites.COPPER);
				graphics.fill(mid + 1, ya + 1, mid + 2, yb + 1, SpeakerSprites.COPPER_DARK);
				wire(graphics, mid, r, yb, true);
				wire(graphics, l, mid - 4, yb, false);
			}
			case BRIDGED -> {
				wire(graphics, l, l + WIRE_IN, yb, false);
				wire(graphics, r - WIRE_IN, r, yb, false);
			}
		}
		for (int row : new int[] {ya, yb}) {
			graphics.fill(l - 2, row - 1, l, row + 2, JACK);
			graphics.fill(r + 1, row - 1, r + 3, row + 2, JACK);
		}
	}

	private static void wire(GuiGraphicsExtractor graphics, int x0, int x1, int y, boolean on) {
		graphics.fill(x0, y, x1 + 1, y + 1, on ? SpeakerSprites.COPPER : WIRE_OFF);
		if (on) {
			graphics.fill(x0, y + 1, x1 + 1, y + 2, SpeakerSprites.COPPER_DARK);
		}
	}
}
