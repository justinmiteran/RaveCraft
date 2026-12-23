package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.AmpPanel;
import com.ravecraft.mod.client.screen.widget.HorizontalBar;
import com.ravecraft.mod.client.screen.widget.IconButton;
import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.controls.Wheel;
import com.ravecraft.mod.core.sockets.RearPlan;
import com.ravecraft.mod.core.sockets.Setting;
import com.ravecraft.mod.core.sockets.SocketLine;
import com.ravecraft.mod.core.sockets.SocketReport;
import com.ravecraft.mod.network.payload.SocketsRequestPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.Supplier;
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
 * The sockets popup, the same for every device: its rear seen from behind (see {@link RearPlan}), each socket with its
 * cable hanging to the device at its end (see {@link SocketColumn}). A mixer shows its whole table, which the wheel
 * scrolls when it is too wide. The server computes the reports; the popup asks for them on opening and then every second.
 */
public final class SocketsPopup extends AbstractContainerEventHandler implements Popup {
	private static final int MIN_WIDTH = 178;
	/** Room beside the title, per badge of a setting and without one. */
	private static final int BADGE_ROOM = 76;
	private static final int TITLE_ROOM = 2 * 8;
	/** Room kept free on each side of the screen. */
	private static final int MARGIN = 4;
	private static final int DIM = 0xA0000000;
	private static final int BAND_X = 7;
	private static final int BAND_Y = 18;
	private static final int FRAME_X = BAND_X + 2;
	private static final int FRAME_Y = BAND_Y + 2;
	private static final int FRAME_PAD = 3;
	private static final int ROW_H = SocketColumn.HEIGHT;
	private static final int BOTTOM = 26;
	private static final int FRAME_EDGE = 0xFF3A3A40;
	private static final int FRAME = 0xFF26262A;
	private static final int BUTTON_W = 56;
	private static final int BUTTON_H = 14;
	/** From the bottom of the window up to the scrollbar, between the band and the button. */
	private static final int BAR_UP = 24;
	/** The popup asks for fresh reports once a second (20 ticks). */
	private static final int REFRESH_TICKS = 20;

	private final BlockPos pos;
	private final Component blockName;
	private final Supplier<RearPlan> rear;
	private final IntFunction<List<Component>> notes;
	private final Button okButton;
	private RearPlan plan;
	private List<SocketReport> reports = List.of();
	private int ticks;
	private int scroll;
	private int shown;
	private int left;
	private int top;
	private int width;
	private int height;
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
		return new IconButton(x, y, size, SpeakerSprites.SOCKETS, Component.translatable(SocketColumn.KEY + "button"),
				onPress);
	}

	/**
	 * The sockets popup of the device at {@code pos}.
	 *
	 * @param parent the screen it opens over
	 * @param pos the block, any one of a mixer's table
	 * @param blockName the block's name, for the title
	 * @param rear the device's rear now: a table changes when a block is placed or broken
	 */
	SocketsPopup(PopupScreen parent, BlockPos pos, Component blockName, Supplier<RearPlan> rear) {
		this(parent, pos, blockName, rear, socket -> List.of());
	}

	/**
	 * The sockets popup of a device whose sockets say more than the server's report, such as a processor's band.
	 *
	 * @param parent the screen it opens over
	 * @param pos the block
	 * @param blockName the block's name, for the title
	 * @param rear the device's rear now
	 * @param notes the lines a socket's tooltip adds under its first one
	 */
	SocketsPopup(PopupScreen parent, BlockPos pos, Component blockName, Supplier<RearPlan> rear,
			IntFunction<List<Component>> notes) {
		this.notes = notes;
		this.pos = pos;
		this.blockName = blockName;
		this.rear = rear;
		plan = rear.get();
		okButton = Button.builder(CommonComponents.GUI_OK, b -> parent.closePopup()).size(BUTTON_W, BUTTON_H).build();
	}

	@Override
	public void layout(int screenWidth, int screenHeight) {
		this.screenWidth = screenWidth;
		this.screenHeight = screenHeight;
		shown = plan.shown(screenWidth - 2 * (MARGIN + FRAME_X));
		scroll = Math.clamp(scroll, 0, plan.blocks() - shown);
		int titled = Minecraft.getInstance().font.width(title()) + (plan.hasSetting() ? plan.settings() * BADGE_ROOM : TITLE_ROOM);
		int wanted = Math.max(Math.max(MIN_WIDTH, titled), shown * plan.blockWidth() + 2 * FRAME_X);
		width = Math.min(wanted, screenWidth - 2 * MARGIN);
		height = FRAME_Y + frameHeight() + 2 + BOTTOM;
		left = (screenWidth - width) / 2;
		top = Math.max(0, (screenHeight - height) / 2);
		okButton.setPosition(left + width - BAND_X - BUTTON_W, top + height - 6 - BUTTON_H);
	}

	@Override
	public void tick() {
		RearPlan now = rear.get();
		if (!now.equals(plan)) {
			plan = now;
			reports = List.of();
			ticks = 0;
			layout(screenWidth, screenHeight);
		}
		if (ticks++ % REFRESH_TICKS == 0) {
			ClientPlayNetworking.send(new SocketsRequestPayload(pos));
		}
	}

	/**
	 * Shows the server's reports, if they are about this popup's device.
	 *
	 * @param from the block they were asked for
	 * @param blocks the sockets of each of its blocks
	 */
	public void show(BlockPos from, List<SocketReport> blocks) {
		if (pos.equals(from)) {
			reports = blocks;
		}
	}

	@Override
	public void close() {
		reports = List.of();
	}

	@Override
	public List<? extends GuiEventListener> children() {
		return List.of(okButton);
	}

	/** The wheel scrolls a table too wide for the screen, a block at a time. */
	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (scrollY != 0) {
			scroll = Math.clamp(scroll - Wheel.step(scrollY), 0, plan.blocks() - shown);
		}
		return true;
	}

	// --- Geometry ---------------------------------------------------------------------------------------------

	private int frameHeight() {
		return plan.rows() * ROW_H + 2 * FRAME_PAD;
	}

	/** The left edge of a shown column, the columns centred in the window. */
	private int columnX(int shownIndex) {
		return left + (width - shown * plan.blockWidth()) / 2 + shownIndex * plan.blockWidth();
	}

	private Component title() {
		return Component.translatable(SocketColumn.KEY + "title", blockName);
	}

	private boolean onScreen(RearPlan.Group group) {
		int column = plan.column(group.block());
		return column >= scroll && column < scroll + shown;
	}

	private int groupX(RearPlan.Group group) {
		return columnX(plan.column(group.block()) - scroll) + group.x();
	}

	private int groupY(RearPlan.Group group) {
		return top + FRAME_Y + FRAME_PAD + group.row() * ROW_H;
	}

	// --- Drawing ----------------------------------------------------------------------------------------------

	@Override
	public void extract(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		Font font = Minecraft.getInstance().font;
		graphics.nextStratum();
		graphics.fill(0, 0, screenWidth, screenHeight, DIM);
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SpeakerSprites.WINDOW, left, top, width, height);
		int titleRight = left + width - BAND_X;
		if (plan.hasSetting() && !reports.isEmpty()) {
			List<Setting> settings = reports.getFirst().settings();
			for (int pair = settings.size() - 1; pair >= 0; pair--) {
				titleRight = badge(graphics, font, badgeText(settings, pair), titleRight) - 2;
			}
			titleRight += 2;
		}
		graphics.text(font, SpeakerSprites.fit(font, title().getString(), titleRight - left - 12), left + 8, top + 6,
				SpeakerSprites.LABEL, false);
		AmpPanel.recessed(graphics, left + BAND_X, top + BAND_Y, width - 2 * BAND_X, frameHeight() + 4);
		for (int i = 0; i < shown; i++) {
			frame(graphics, columnX(i));
		}
		plan.groups().stream().filter(this::onScreen).forEach(group -> group(graphics, font, group, mouseX, mouseY));
		HorizontalBar.draw(graphics, left + FRAME_X, top + height - BAR_UP, width - 2 * FRAME_X,
				new HorizontalBar.Columns(plan.blocks(), shown, scroll));
		okButton.extractRenderState(graphics, mouseX, mouseY, a);
	}

	/** A setting's name, after its pair's letters when each pair has its own. */
	private static Component badgeText(List<Setting> settings, int pair) {
		Component name = Component.translatable(SocketColumn.KEY + "setting." + settings.get(pair).id());
		if (settings.size() == 1) {
			return name;
		}
		return Component.literal((char) ('A' + 2 * pair) + "-" + (char) ('B' + 2 * pair) + " ").append(name);
	}

	/** A copper badge ending at {@code right}, in the title band; returns its left edge. */
	private int badge(GuiGraphicsExtractor graphics, Font font, Component setting, int right) {
		int w = font.width(setting) + 6;
		int x = right - w;
		graphics.fill(x, top + 4, x + w, top + 15, SpeakerSprites.COPPER_DARK);
		graphics.fill(x, top + 4, x + w - 1, top + 14, SpeakerSprites.COPPER);
		graphics.text(font, setting, x + 3, top + 6, SpeakerSprites.TEXT, false);
		return x;
	}

	/** The frame of one block. */
	private void frame(GuiGraphicsExtractor graphics, int x) {
		int y = top + FRAME_Y;
		int right = x + plan.blockWidth() - 1;
		int bottom = y + frameHeight();
		graphics.fill(x + 1, y, right, bottom, FRAME_EDGE);
		graphics.fill(x + 2, y + 1, right - 1, bottom - 1, FRAME);
	}

	/** A group: its name, its plate, then each of its sockets with its tooltip. */
	private void group(GuiGraphicsExtractor graphics, Font font, RearPlan.Group group, int mouseX, int mouseY) {
		int x = groupX(group);
		int y = groupY(group);
		SocketColumn.plate(graphics, font, x, y, group);
		for (int i = 0; i < group.sockets().size(); i++) {
			SocketColumn column = new SocketColumn(plan.id(), group, i, x, y);
			SocketLine line = line(group.block(), column.socket());
			column.draw(graphics, font, line);
			if (line != null && column.over(mouseX, mouseY)) {
				List<Component> tip = new ArrayList<>(column.tooltip(line, reports.get(group.block()).setting(column.socket())));
				tip.addAll(1, notes.apply(column.socket()));
				graphics.setComponentTooltipForNextFrame(font, tip, mouseX, mouseY);
			}
		}
	}

	/** What the server says of a socket; null until it answers. */
	private @Nullable SocketLine line(int block, int socket) {
		if (block >= reports.size()) {
			return null;
		}
		return reports.get(block).lines().stream().filter(line -> line.socket() == socket).findFirst().orElse(null);
	}
}
