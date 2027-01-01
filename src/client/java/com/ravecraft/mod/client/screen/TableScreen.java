package com.ravecraft.mod.client.screen;

import com.mojang.blaze3d.platform.Window;
import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.client.audio.render.PflSelection;
import com.ravecraft.mod.client.screen.widget.HorizontalBar;
import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.ScreenScale;
import com.ravecraft.mod.core.controls.Wheel;
import com.ravecraft.mod.core.ui.ColumnBar;
import com.ravecraft.mod.world.cable.MixerRows;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * What the windows of every mixer share: the table and its refresh, the interface scale that lets the window fit, the
 * title and the sockets button, and the wheel and the bar that scroll the strips. Each change goes to the server at
 * once. The screen follows the table's blocks: placing or breaking one rebuilds it.
 */
abstract class TableScreen extends PopupScreen {
	private static final int TITLE_X = 7;
	private static final int TITLE_Y = 6;
	private static final int BUTTON = 15;
	private static final int BUTTON_Y = 3;

	private final BlockPos pos;
	private final MixerMeters meters;
	private final PflSelection pfl;
	private MixerTable table;
	private Frame frame = new Frame(0, 0, 0, 0);
	private int scroll;
	private final HorizontalBar bar = new HorizontalBar(this::show);

	/**
	 * Where the window is.
	 *
	 * @param x its left edge
	 * @param y its top
	 * @param w its width
	 * @param h its height
	 */
	record Frame(int x, int y, int w, int h) {
	}

	/**
	 * The screen of the table the mixer block at {@code pos} belongs to.
	 *
	 * @param pos a block of the table
	 * @param title the title
	 * @param meters the client's mixer meters
	 * @param pfl the voies listened to in the headphones, cleared when the screen closes
	 */
	protected TableScreen(BlockPos pos, Component title, MixerMeters meters, PflSelection pfl) {
		super(title);
		this.pos = pos;
		this.meters = meters;
		this.pfl = pfl;
	}

	/** The least width the window needs, or 0 when it adapts. */
	abstract int leastWidth();

	/** The least height the window needs. */
	abstract int leastHeight();

	/** Places the window on the screen, whose scale is now set. */
	abstract Frame place();

	/** What the title may take, up to the sockets button. */
	int titleRoom() {
		return frame.w() - BUTTON - 2 * TITLE_X;
	}

	/** How many strips do not fit: as far as the wheel scrolls. */
	abstract int hidden();

	/** Adds the window's controls, the sockets button aside. */
	abstract void addControls();

	/** Draws what lies under the controls. */
	abstract void back(GuiGraphicsExtractor graphics);

	/** Draws the labels and the meters. */
	abstract void front(GuiGraphicsExtractor graphics);

	/** The table, read before any of the methods above is called. */
	final MixerTable table() {
		return table;
	}

	final MixerMeters meters() {
		return meters;
	}

	final PflSelection pfl() {
		return pfl;
	}

	final Frame frame() {
		return frame;
	}

	/** The first strip shown. */
	final int scroll() {
		return scroll;
	}

	/** Scrolls as near to a strip as the table allows; the next rebuild shows it. */
	final void scrollTo(int strip) {
		scroll = Math.clamp(strip, 0, hidden());
	}

	@Override
	protected final void init() {
		if (minecraft.level == null) {
			return;
		}
		if (table == null || !MixerRows.tableBlocks(minecraft.level, pos).equals(table.blocks())) {
			table = MixerTable.of(minecraft.level, pos);
		}
		Window window = minecraft.getWindow();
		int high = ScreenScale.fit(playerScale(), window.getHeight(), leastHeight());
		scale(ScreenScale.fit(high, window.getWidth(), leastWidth()));
		frame = place();
		scrollTo(scroll);
		addRenderableWidget(SocketsPopup.button(frame.x() + frame.w() - BUTTON - 3, frame.y() + BUTTON_Y, BUTTON,
				() -> openPopup(new SocketsPopup(this, pos, title, () -> table.rear()))));
		addControls();
	}

	/** The interface scale the player's options ask for. */
	private int playerScale() {
		return minecraft.getWindow().calculateScale(minecraft.options.guiScale().get(), minecraft.isEnforceUnicode());
	}

	/** Draws the interface at {@code scale} while the screen is open: the window is larger than some screens. */
	private void scale(int scale) {
		Window window = minecraft.getWindow();
		window.setGuiScale(scale);
		width = window.getGuiScaledWidth();
		height = window.getGuiScaledHeight();
	}

	@Override
	public void tick() {
		super.tick();
		if (minecraft.level == null || table == null) {
			return;
		}
		List<BlockPos> blocks = MixerRows.tableBlocks(minecraft.level, pos);
		if (blocks.isEmpty()) {
			onClose();
			return;
		}
		boolean moved = !blocks.equals(table.blocks());
		if (moved) {
			table.flush();
		}
		if (table.tick(minecraft.level) || moved) {
			rebuildWidgets();
		}
	}

	@Override
	public void removed() {
		if (table != null) {
			table.flush();
		}
		pfl.clear();
		scale(playerScale());
		super.removed();
	}

	/** The wheel turns the control under the mouse, or scrolls the table a strip at a time. */
	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (super.mouseScrolled(x, y, scrollX, scrollY) || table == null || scrollY == 0) {
			return true;
		}
		show(scroll - Wheel.step(scrollY));
		return true;
	}

	/** Adds the bar under the strips; a drag goes on when it is the bar that had the window made again. */
	final void addBar(int y, ColumnBar.View view) {
		bar.place(y, view);
		addRenderableWidget(bar);
		if (bar.dragging()) {
			setFocused(bar);
		}
	}

	/** Scrolls to a strip, and rebuilds the window when that moves it. */
	private void show(int strip) {
		int before = scroll;
		scrollTo(strip);
		if (scroll != before) {
			rebuildWidgets();
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractBackground(graphics, mouseX, mouseY, a);
		if (table != null) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SpeakerSprites.WINDOW, frame.x(), frame.y(), frame.w(),
					frame.h());
			back(graphics);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		if (table != null) {
			graphics.text(font, SpeakerSprites.fit(font, title.getString(), titleRoom()),
					frame.x() + TITLE_X, frame.y() + TITLE_Y, SpeakerSprites.LABEL, false);
			front(graphics);
		}
		super.extractRenderState(graphics, mouseX, mouseY, a);
	}
}
