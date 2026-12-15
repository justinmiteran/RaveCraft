package com.ravecraft.mod.client.screen;

import static com.ravecraft.mod.client.screen.MixerLayout.GAP;
import static com.ravecraft.mod.client.screen.MixerLayout.MASTER_W;
import static com.ravecraft.mod.client.screen.MixerLayout.PITCH;
import static com.ravecraft.mod.client.screen.MixerLayout.SIDE;
import static com.ravecraft.mod.client.screen.MixerLayout.TOP;

import com.mojang.blaze3d.platform.Window;
import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.client.audio.render.PflSelection;
import com.ravecraft.mod.client.screen.widget.HorizontalBar;
import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.ScreenScale;
import com.ravecraft.mod.core.controls.Wheel;
import com.ravecraft.mod.world.cable.MixerRows;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * A mixer table's screen: a strip per voie, the Aux two to a column, then the Master pinned on the right. When the
 * table is wider than the window, the wheel scrolls it a column at a time and a bar under the strips shows where.
 * Each change goes to the server at once. The screen follows the table's blocks: placing or breaking one rebuilds it.
 */
public class MixerScreen extends PopupScreen {
	private static final int TITLE_X = 7;
	private static final int TITLE_Y = 6;
	private static final int BUTTON = 15;
	private static final int BUTTON_Y = 3;
	/** What a meter keeps of its peak from one tick to the next. */
	private static final float DECAY = 0.7f;

	private final BlockPos pos;
	private final MixerMeters meters;
	private final PflSelection pfl;
	private MixerTable table;
	private MixerLayout layout;
	private int scroll;
	private int shown;
	private int left;
	private int top;
	private int windowW;

	/**
	 * What the strips draw from: the table, its layout, its meters and the voies listened to.
	 *
	 * @param table the table
	 * @param layout its layout
	 * @param meters the meters
	 * @param pfl the voies listened to in the headphones
	 */
	record View(MixerTable table, MixerLayout layout, MixerMeters meters, PflSelection pfl) {
	}

	/**
	 * The screen of the table the mixer block at {@code pos} belongs to.
	 *
	 * @param pos a block of the table
	 * @param title the title
	 * @param meters the client's mixer meters
	 * @param pfl the voies listened to in the headphones, cleared when the screen closes
	 */
	public MixerScreen(BlockPos pos, Component title, MixerMeters meters, PflSelection pfl) {
		super(title);
		this.pos = pos;
		this.meters = meters;
		this.pfl = pfl;
	}

	/** The scrolling columns: one per voie, then one per two Aux. */
	private int columns() {
		return table.voies() + (table.auxes() + 1) / 2;
	}

	@Override
	protected void init() {
		if (minecraft.level == null) {
			return;
		}
		if (table == null || !MixerRows.tableBlocks(minecraft.level, pos).equals(table.blocks())) {
			table = MixerTable.of(minecraft.level, pos);
		}
		scale(ScreenScale.fit(playerScale(), minecraft.getWindow().getHeight(), MixerLayout.leastScreenH(table.auxes())));
		layout = MixerLayout.of(table.auxes(), height);
		int room = (width - 2 * SIDE - MASTER_W - 2 * GAP) / PITCH;
		shown = Math.max(1, Math.min(columns(), room));
		scroll = Math.clamp(scroll, 0, columns() - shown);
		windowW = 2 * SIDE + shown * PITCH + 2 * GAP + MASTER_W;
		left = (width - windowW) / 2;
		top = Math.max(0, (height - layout.windowH()) / 2);
		addRenderableWidget(SocketsPopup.button(left + windowW - BUTTON - 3, top + BUTTON_Y, BUTTON,
				() -> openPopup(new SocketsPopup(this, pos, title, () -> table.rear()))));
		for (int i = 0; i < shown; i++) {
			addColumn(scroll + i, columnX(i));
		}
		BusStrip.addMaster(this::addRenderableWidget, table, layout, masterX(), top + TOP);
	}

	/** The interface scale the player's options ask for. */
	private int playerScale() {
		return minecraft.getWindow().calculateScale(minecraft.options.guiScale().get(), minecraft.isEnforceUnicode());
	}

	/** Draws the interface at {@code scale} while the screen is open: a large table is taller than some screens. */
	private void scale(int scale) {
		Window window = minecraft.getWindow();
		window.setGuiScale(scale);
		width = window.getGuiScaledWidth();
		height = window.getGuiScaledHeight();
	}

	/** Adds the controls of a column: a voie's strip, or up to two Aux. */
	private void addColumn(int column, int x) {
		if (column < table.voies()) {
			VoieStrip.add(this::addRenderableWidget, new View(table, layout, meters, pfl), column, x, top + TOP);
			return;
		}
		for (int aux : auxes(column)) {
			BusStrip.addAux(this::addRenderableWidget, table, layout, aux, x, auxY(aux));
		}
	}

	/** The Aux of an Aux column, top first. */
	private List<Integer> auxes(int column) {
		int first = (column - table.voies()) * 2;
		return first + 1 < table.auxes() ? List.of(first, first + 1) : List.of(first);
	}

	private int auxY(int aux) {
		return top + TOP + aux % 2 * (layout.half() + 2);
	}

	/** A shown column's left edge; the Aux sit a gap to the right of the voies. */
	private int columnX(int shownIndex) {
		int x = left + SIDE + shownIndex * PITCH;
		return scroll + shownIndex >= table.voies() ? x + GAP : x;
	}

	private int masterX() {
		return left + windowW - SIDE - MASTER_W;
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
			return;
		}
		meters.fall(DECAY);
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

	/** The wheel turns the control under the mouse, or scrolls the table a column at a time. */
	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (super.mouseScrolled(x, y, scrollX, scrollY) || table == null || scrollY == 0) {
			return true;
		}
		int next = Math.clamp(scroll - Wheel.step(scrollY), 0, columns() - shown);
		if (next != scroll) {
			scroll = next;
			rebuildWidgets();
		}
		return true;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractBackground(graphics, mouseX, mouseY, a);
		if (table == null) {
			return;
		}
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SpeakerSprites.WINDOW, left, top, windowW,
				layout.windowH());
		for (int i = 0; i < shown; i++) {
			if (scroll + i < table.voies()) {
				VoieStrip.back(graphics, layout, columnX(i), top + TOP);
			}
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		if (table != null) {
			graphics.text(font, SpeakerSprites.fit(font, title.getString(), windowW - BUTTON - 2 * TITLE_X),
					left + TITLE_X, top + TITLE_Y, SpeakerSprites.LABEL, false);
			View view = new View(table, layout, meters, pfl);
			for (int i = 0; i < shown; i++) {
				front(graphics, view, scroll + i, columnX(i));
			}
			BusStrip.master(graphics, font, view, masterX(), top + TOP);
			bar(graphics);
		}
		super.extractRenderState(graphics, mouseX, mouseY, a);
	}

	private void front(GuiGraphicsExtractor graphics, View view, int column, int x) {
		if (column < table.voies()) {
			VoieStrip.front(graphics, font, view, column, x, top + TOP);
			return;
		}
		for (int aux : auxes(column)) {
			BusStrip.aux(graphics, font, view, aux, x, auxY(aux));
		}
	}

	/** The scrollbar under the strips, when the table does not fit. */
	private void bar(GuiGraphicsExtractor graphics) {
		int y = top + TOP + layout.height() + (MixerLayout.BOTTOM - HorizontalBar.HEIGHT) / 2;
		HorizontalBar.draw(graphics, left + SIDE, y, shown * PITCH + GAP,
				new HorizontalBar.Columns(columns(), shown, scroll));
	}
}
