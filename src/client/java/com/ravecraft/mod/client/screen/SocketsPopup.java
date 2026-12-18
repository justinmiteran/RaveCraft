package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.AmpPanel;
import com.ravecraft.mod.client.screen.widget.IconButton;
import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.core.sockets.Peer;
import com.ravecraft.mod.core.sockets.SocketLine;
import com.ravecraft.mod.core.sockets.SocketReport;
import com.ravecraft.mod.network.payload.SocketsRequestPayload;
import java.util.List;
import java.util.stream.IntStream;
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
 * The sockets popup: the back of an amplifier, a media player or a mixer block, its jacks in their order on the block
 * seen from behind ({@link SocketRear}), inputs described on the left and outputs on the right, each socket wired in
 * its cable's colour to its label (see {@link SocketLabel}). The server computes the report; the popup asks for it on
 * opening and then every second.
 */
public final class SocketsPopup extends AbstractContainerEventHandler implements Popup {
	private static final int WIDTH = 240;
	private static final int HEIGHT = 150;
	private static final int DIM = 0xA0000000;
	private static final int BAND_X = 7;
	private static final int BAND_Y = 18;
	private static final int BAND_W = WIDTH - 14;
	private static final int BAND_H = 106;
	private static final int PLATE_Y = 60;
	private static final int PLATE_H = 21;
	private static final int PLATE_W = 32;
	private static final int IN_PLATE_X = 86;
	private static final int OUT_PLATE_X = 122;
	private static final int PLAYER_PLATE_X = 104;
	private static final int PLATE = 0xFF46464C;
	private static final int PLATE_LIGHT = 0xFF5E5E66;
	private static final int PLATE_DARK = 0xFF34343A;
	private static final int HOLE = 0xFF141414;
	private static final int JACK = 9;
	private static final int AUX_PLATE_X = 129;
	private static final int AUX_PLATE_Y = 82;
	private static final int AUX_PLATE_W = 17;
	private static final int AUX_PLATE_H = 13;
	private static final int MASTER_LEFT = 5;
	private static final int IN_LABEL_X = 11;
	private static final int OUT_LABEL_X = WIDTH - 11 - SocketLabel.WIDTH;
	private static final int HEADING_Y = 22;
	private static final int WIRE_DY = 4;
	private static final int BLACK_CABLE = 0xFF2A2A2A;
	private static final int BUTTON_W = 56;
	private static final int BUTTON_H = 14;
	/** The popup asks for a fresh report once a second (20 ticks). */
	private static final int REFRESH_TICKS = 20;

	private final BlockPos pos;
	private final Component blockName;
	private final SocketRear rear;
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
	 * @param pos the block
	 * @param blockName the block's name, for the title
	 * @param rear the kind of block
	 */
	SocketsPopup(PopupScreen parent, BlockPos pos, Component blockName, SocketRear rear) {
		this.pos = pos;
		this.blockName = blockName;
		this.rear = rear;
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

	private int jackX(int socket) {
		return left + rear.jackX(socket);
	}

	private int jackY(int socket) {
		return top + rear.jackY(socket);
	}

	private int labelX(int socket) {
		return left + (rear.output(socket) ? OUT_LABEL_X : IN_LABEL_X);
	}

	private int labelY(int socket) {
		return top + rear.labelY(rear.row(socket));
	}

	private Component name(int socket) {
		return Component.translatable(SocketLabel.KEY + "socket." + rear.id() + "." + socket).withColor(rear.color(socket));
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
		if (rear.hasInputs()) {
			graphics.text(font, Component.translatable(SocketLabel.KEY + "inputs"), left + IN_LABEL_X, top + HEADING_Y,
					SpeakerSprites.MUTED, false);
		}
		graphics.text(font, Component.translatable(SocketLabel.KEY + "outputs"), left + OUT_LABEL_X, top + HEADING_Y,
				SpeakerSprites.MUTED, false);
	}

	/**
	 * The rear as on the block: inputs on steel plates, outputs on copper-edged ones (a mixer's voie 2 plate turns
	 * copper on the Master block, whose Master outputs take its place); then the jacks the block has.
	 */
	private void plate(GuiGraphicsExtractor graphics) {
		boolean master = report != null && report.lines().stream().anyMatch(line -> line.socket() == MASTER_LEFT);
		switch (rear) {
			case AMP -> {
				plateAt(graphics, IN_PLATE_X, PLATE_Y, PLATE_W, PLATE_H, false);
				plateAt(graphics, OUT_PLATE_X, PLATE_Y, PLATE_W, PLATE_H, true);
			}
			case PLAYER -> plateAt(graphics, PLAYER_PLATE_X, PLATE_Y, PLATE_W, PLATE_H, false);
			case MIXER -> {
				plateAt(graphics, IN_PLATE_X, PLATE_Y, PLATE_W, PLATE_H, master);
				plateAt(graphics, OUT_PLATE_X, PLATE_Y, PLATE_W, PLATE_H, false);
				plateAt(graphics, AUX_PLATE_X, AUX_PLATE_Y, AUX_PLATE_W, AUX_PLATE_H, true);
			}
		}
		IntStream sockets = report == null ? rear.sockets() : report.lines().stream().mapToInt(SocketLine::socket);
		sockets.forEach(socket -> jack(graphics, jackX(socket), jackY(socket), rear.color(socket)));
	}

	/** A flat plate, its rim lit from the top left: copper-edged or steel. */
	private void plateAt(GuiGraphicsExtractor graphics, int px, int py, int w, int h, boolean copper) {
		int x = left + px;
		int y = top + py;
		graphics.fill(x, y, x + w, y + h, copper ? SpeakerSprites.COPPER_DARK : PLATE_DARK);
		graphics.fill(x, y, x + w - 1, y + h - 1, copper ? SpeakerSprites.COPPER : PLATE_LIGHT);
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, PLATE);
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

	/** A 2 px elbow wire, up or down out of the jack towards its label, then across to the label's side; the lower line darker. */
	private void wire(GuiGraphicsExtractor graphics, int socket, int color) {
		int x = jackX(socket) + JACK / 2 - 1;
		int toX = rear.output(socket) ? labelX(socket) - 2 : labelX(socket) + SocketLabel.WIDTH + 1;
		int toY = labelY(socket) + WIRE_DY - 1;
		int fromY = toY < jackY(socket) ? jackY(socket) : jackY(socket) + JACK;
		graphics.fill(x, Math.min(fromY, toY), x + 2, Math.max(fromY, toY) + 2, color);
		hLine(graphics, Math.min(x, toX), Math.max(x, toX) + 2, toY, color, darker(color));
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
