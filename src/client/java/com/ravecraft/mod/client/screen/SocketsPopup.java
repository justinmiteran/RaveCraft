package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.AmpPanel;
import com.ravecraft.mod.client.screen.widget.IconButton;
import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.cable.NetworkPalette;
import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.core.sockets.Peer;
import com.ravecraft.mod.core.sockets.SocketLine;
import com.ravecraft.mod.core.sockets.SocketReport;
import com.ravecraft.mod.network.payload.SocketsRequestPayload;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * The sockets popup: the back of an amplifier or a media player as a flat plate, inputs described on the left and
 * outputs on the right, each socket wired in its cable's colour to its label (see {@link SocketLabel}). The server
 * computes the report; the popup asks for it on opening and then every second.
 */
public final class SocketsPopup extends AbstractContainerEventHandler implements Popup {
	private static final int WIDTH = 240;
	private static final int HEIGHT = 150;
	private static final int DIM = 0xA0000000;
	private static final int BAND_X = 7;
	private static final int BAND_Y = 18;
	private static final int BAND_W = WIDTH - 14;
	private static final int BAND_H = 106;
	private static final int PLATE_X = 92;
	private static final int PLATE_Y = 44;
	private static final int PLATE_W = 56;
	private static final int PLATE_H = 54;
	private static final int PLATE = 0xFF46464C;
	private static final int PLATE_LIGHT = 0xFF5E5E66;
	private static final int PLATE_DARK = 0xFF34343A;
	private static final int HOLE = 0xFF141414;
	private static final int JACK = 9;
	private static final int IN_X = PLATE_X + 9;
	private static final int OUT_X = PLATE_X + PLATE_W - 9 - JACK;
	private static final int[] JACK_Y = {PLATE_Y + 12, PLATE_Y + 33};
	private static final int IN_LABEL_X = 11;
	private static final int OUT_LABEL_X = WIDTH - 11 - SocketLabel.WIDTH;
	private static final int HEADING_Y = 22;
	private static final int[] LABEL_Y = {34, 82};
	private static final int WIRE_DY = 4;
	private static final int BLACK_CABLE = 0xFF2A2A2A;
	private static final int BUTTON_W = 56;
	private static final int BUTTON_H = 14;
	/** The popup asks for a fresh report once a second (20 ticks). */
	private static final int REFRESH_TICKS = 20;

	private final BlockPos pos;
	private final Component blockName;
	private final boolean amp;
	private final Button okButton;
	private @Nullable SocketReport report;
	private int ticks;
	private int left;
	private int top;
	private int screenWidth;
	private int screenHeight;

	/**
	 * Builds the square button that opens this popup, the same in every screen.
	 *
	 * @param x the button's left edge
	 * @param y the button's top edge
	 * @param size the button's side
	 * @param onPress opens the popup
	 * @return the button, to add to the screen
	 */
	public static IconButton button(int x, int y, int size, Runnable onPress) {
		return new IconButton(x, y, size, SpeakerSprites.SOCKETS, Component.translatable(SocketLabel.KEY + "button"),
				onPress);
	}

	/**
	 * The sockets popup of the block at {@code pos}.
	 *
	 * @param parent the screen it opens over
	 * @param pos the amplifier or media player
	 * @param blockName the block's name, for the title
	 * @param amp true for an amplifier, false for a media player
	 */
	public SocketsPopup(PopupScreen parent, BlockPos pos, Component blockName, boolean amp) {
		this.pos = pos;
		this.blockName = blockName;
		this.amp = amp;
		okButton = Button.builder(CommonComponents.GUI_OK, b -> parent.closePopup()).size(BUTTON_W, BUTTON_H).build();
	}

	@Override
	public void layout(int screenWidth, int screenHeight) {
		this.screenWidth = screenWidth;
		this.screenHeight = screenHeight;
		left = (screenWidth - WIDTH) / 2;
		top = (screenHeight - HEIGHT) / 2;
		okButton.setPosition(left + WIDTH - 7 - BUTTON_W, top + HEIGHT - 6 - BUTTON_H);
	}

	@Override
	public void tick() {
		if (ticks++ % REFRESH_TICKS == 0) {
			ClientPlayNetworking.send(new SocketsRequestPayload(pos));
		}
	}

	/**
	 * Shows the server's report, if it is about this popup's block.
	 *
	 * @param from the block the report is about
	 * @param shown its sockets
	 */
	public void show(BlockPos from, SocketReport shown) {
		if (pos.equals(from)) {
			report = shown;
		}
	}

	@Override
	public void close() {
		report = null;
	}

	@Override
	public List<? extends GuiEventListener> children() {
		return List.of(okButton);
	}

	// --- Geometry ---------------------------------------------------------------------------------------------

	private boolean output(int socket) {
		return !amp || socket >= 2;
	}

	private int row(int socket) {
		return amp ? socket % 2 : socket;
	}

	private int jackX(int socket) {
		return left + (output(socket) ? OUT_X : IN_X);
	}

	private int jackY(int socket) {
		return top + JACK_Y[row(socket)];
	}

	private int labelX(int socket) {
		return left + (output(socket) ? OUT_LABEL_X : IN_LABEL_X);
	}

	private int labelY(int socket) {
		return top + LABEL_Y[row(socket)];
	}

	private Component name(int socket) {
		return Component.translatable(SocketLabel.KEY + "socket." + (amp ? "amp." : "player.") + socket)
				.withColor(row(socket) == 0 ? NetworkPalette.ORANGE : NetworkPalette.BLUE);
	}

	// --- Drawing ----------------------------------------------------------------------------------------------

	@Override
	public void extract(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		Font font = Minecraft.getInstance().font;
		graphics.nextStratum();
		graphics.fill(0, 0, screenWidth, screenHeight, DIM);
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SpeakerSprites.WINDOW, left, top, WIDTH, HEIGHT);
		int badgeLeft = report == null ? left + WIDTH - 7 : badge(graphics, font, report);
		Component title = Component.translatable(SocketLabel.KEY + "title", blockName);
		graphics.text(font, SpeakerSprites.fit(font, title.getString(), badgeLeft - left - 12), left + 8, top + 6,
				SpeakerSprites.LABEL, false);
		AmpPanel.recessed(graphics, left + BAND_X, top + BAND_Y, BAND_W, BAND_H);
		headings(graphics, font);
		plate(graphics);
		if (report != null) {
			for (SocketLine line : report.lines()) {
				socket(graphics, font, line);
			}
			tooltip(graphics, font, report, mouseX, mouseY);
		}
		okButton.extractRenderState(graphics, mouseX, mouseY, a);
	}

	/** The copper badge of the block's setting at the title's right; returns its left edge. */
	private int badge(GuiGraphicsExtractor graphics, Font font, SocketReport shown) {
		Component setting = Component.translatable(SocketLabel.KEY + "setting." + shown.setting().id());
		int w = font.width(setting) + 6;
		int x = left + WIDTH - 7 - w;
		graphics.fill(x, top + 4, x + w, top + 15, SpeakerSprites.COPPER_DARK);
		graphics.fill(x, top + 4, x + w - 1, top + 14, SpeakerSprites.COPPER);
		graphics.text(font, setting, x + 3, top + 6, SpeakerSprites.TEXT, false);
		return x;
	}

	private void headings(GuiGraphicsExtractor graphics, Font font) {
		if (amp) {
			graphics.text(font, Component.translatable(SocketLabel.KEY + "inputs"), left + IN_LABEL_X, top + HEADING_Y,
					SpeakerSprites.MUTED, false);
		}
		graphics.text(font, Component.translatable(SocketLabel.KEY + "outputs"), left + OUT_LABEL_X, top + HEADING_Y,
				SpeakerSprites.MUTED, false);
	}

	/** The flat plate, lit from the top left, with its jacks and the copper line under the amp's outputs. */
	private void plate(GuiGraphicsExtractor graphics) {
		int x = left + PLATE_X;
		int y = top + PLATE_Y;
		graphics.fill(x, y, x + PLATE_W, y + PLATE_H, PLATE_DARK);
		graphics.fill(x, y, x + PLATE_W - 1, y + PLATE_H - 1, PLATE_LIGHT);
		graphics.fill(x + 1, y + 1, x + PLATE_W - 1, y + PLATE_H - 1, PLATE);
		int sockets = amp ? 4 : 2;
		for (int socket = 0; socket < sockets; socket++) {
			jack(graphics, jackX(socket), jackY(socket), row(socket) == 0 ? NetworkPalette.ORANGE : NetworkPalette.BLUE);
		}
		if (amp) {
			int lineY = top + JACK_Y[1] + JACK + 3;
			graphics.fill(left + OUT_X - 2, lineY, left + OUT_X + JACK + 2, lineY + 1, SpeakerSprites.COPPER);
		}
	}

	private static void jack(GuiGraphicsExtractor graphics, int x, int y, int ring) {
		graphics.fill(x, y, x + JACK, y + JACK, ring);
		graphics.fill(x + 2, y + 2, x + JACK - 2, y + JACK - 2, HOLE);
	}

	/** A socket's wire (none when it is free) and its label. */
	private void socket(GuiGraphicsExtractor graphics, Font font, SocketLine line) {
		int socket = line.socket();
		if (line.peer() instanceof Peer.Linked linked) {
			wire(graphics, socket, linked.color() == Segment.NO_COLOR ? BLACK_CABLE : 0xFF000000 | linked.color());
		}
		SocketLabel.draw(graphics, font, labelX(socket), labelY(socket), name(socket), line);
	}

	/** A 2 px elbow wire from the jack's side to the label's, the lower line darker. */
	private void wire(GuiGraphicsExtractor graphics, int socket, int color) {
		boolean out = output(socket);
		int fromX = out ? jackX(socket) + JACK : jackX(socket);
		int fromY = jackY(socket) + JACK / 2 - 1;
		int toX = out ? labelX(socket) - 2 : labelX(socket) + SocketLabel.WIDTH + 1;
		int toY = labelY(socket) + WIRE_DY - 1;
		int midX = (fromX + toX) / 2;
		int dark = darker(color);
		hLine(graphics, Math.min(fromX, midX), Math.max(fromX, midX), fromY, color, dark);
		graphics.fill(midX, Math.min(fromY, toY), midX + 2, Math.max(fromY, toY) + 2, color);
		hLine(graphics, Math.min(midX, toX), Math.max(midX, toX) + 2, toY, color, dark);
	}

	private static void hLine(GuiGraphicsExtractor graphics, int x1, int x2, int y, int color, int dark) {
		graphics.fill(x1, y, x2, y + 1, color);
		graphics.fill(x1, y + 1, x2, y + 2, dark);
	}

	private static int darker(int color) {
		int r = (color >> 16 & 0xFF) * 7 / 10;
		int g = (color >> 8 & 0xFF) * 7 / 10;
		int b = (color & 0xFF) * 7 / 10;
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	/** The tooltip of the socket under the mouse, over its jack or its label. */
	private void tooltip(GuiGraphicsExtractor graphics, Font font, SocketReport shown, int mouseX, int mouseY) {
		for (SocketLine line : shown.lines()) {
			int s = line.socket();
			boolean overJack = mouseX >= jackX(s) && mouseX < jackX(s) + JACK && mouseY >= jackY(s)
					&& mouseY < jackY(s) + JACK;
			if (overJack || SocketLabel.over(labelX(s), labelY(s), mouseX, mouseY)) {
				graphics.setComponentTooltipForNextFrame(font, SocketLabel.tooltip(name(s), line, shown.setting()),
						mouseX, mouseY);
				return;
			}
		}
	}
}
