package com.ravecraft.mod.client.screen.widget;

import com.ravecraft.mod.core.ui.RowDrag;
import com.ravecraft.mod.core.ui.RowPress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * A recessed panel of fixed-height rows with wheel scrolling and a thin scrollbar: the base of the queue, the library
 * and the folder lists. Subclasses hand over each row as a {@link ListRow}, built for the frame; this class finds the
 * row under the mouse, lights it up, and hands it the drawing, the click and the tooltip, the row dealing with its own
 * items. A click that did something plays the button sound. {@link ListScrolling} scrolls it and {@link RowPainter}
 * draws its rows.
 *
 * <p>A list that reorders gives a {@link #dropRange()}: pressing one of its {@link ListRow#draggable() draggable} rows
 * away from the items and moving past {@link RowDrag#THRESHOLD} drags it, with an insertion line and scrolling near the
 * edges; releasing inside the list calls {@link #onMove}. A press that never moves stays a click on the row.
 */
public abstract class RowList extends AbstractWidget {
	protected static final int PAD = 2;
	protected static final int HOVER = 0x30FFFFFF;

	private final int rowH;
	private final ListScrolling scrolling;
	/** The press on a draggable row, which may become a drag. */
	private final RowPress press = new RowPress();
	private final RowPainter painter;
	private final Minecraft minecraft = Minecraft.getInstance();

	/** An empty list of rows {@code rowH} high. */
	protected RowList(int x, int y, int width, int height, int rowH, Component label) {
		super(x, y, width, height, label);
		this.rowH = rowH;
		this.scrolling = new ListScrolling(rowH);
		this.painter = new RowPainter(rowH);
	}

	/** How many rows the list holds. */
	protected abstract int rowCount();

	/** Row {@code index}, from 0 to {@link #rowCount()} - 1. */
	protected abstract ListRow row(int index);

	/** Drawn instead of the rows when {@link #rowCount()} is 0. */
	protected void drawEmpty(GuiGraphicsExtractor graphics, Font font) {
	}

	/**
	 * The gaps a dragged row may be dropped at, {@code {min, max}} (gap 0 is above row 0, n below row n−1); null when
	 * the list does not reorder.
	 */
	protected int @Nullable [] dropRange() {
		return null;
	}

	/** Row {@code fromRow} was dropped at {@code gap}, a gap other than the two around it. */
	protected void onMove(int fromRow, int gap) {
	}

	/** Forgets a drag in progress, for a list whose rows changed under it. */
	protected final void cancelDrag() {
		press.cancel();
	}

	/** Scrolls back to the top. */
	protected final void resetScroll() {
		scrolling.reset();
	}

	/** The top of the first row, scroll aside. */
	protected final int innerTop() {
		return getY() + PAD;
	}

	private int innerHeight() {
		return height - 2 * PAD;
	}

	private ListScrolling.View view() {
		return new ListScrolling.View(getX(), getX() + width, innerTop(), innerHeight(), rowCount());
	}

	/** Right edge of the rows, left of the scrollbar when there is one. */
	protected final int rowRight() {
		return scrolling.rowRight(view());
	}

	private int rowAt(double mouseX, double mouseY) {
		return view().contains(mouseX, mouseY) ? scrolling.rowAt(mouseY, view()) : -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (!isActive() || !isValidClickButton(event.buttonInfo())) {
			return false;
		}
		cancelDrag();
		if (scrolling.press(event.x(), event.y(), view())) {
			return true;
		}
		int index = rowAt(event.x(), event.y());
		return index >= 0 && pressRow(index, event, doubleClick);
	}

	/** A press on row {@code index}: starts a drag on a draggable row away from its items, else clicks the row. */
	private boolean pressRow(int index, MouseButtonEvent event, boolean doubleClick) {
		Font font = minecraft.font;
		ListRow row = row(index);
		if (dropRange() != null && row.draggable() && !row.onItem(font, event.x(), rowRight())) {
			press.press(index, event.y(), doubleClick);
			return true;
		}
		if (row.clickAt(font, event.x(), rowRight(), doubleClick)) {
			playDownSound(minecraft.getSoundManager());
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (press.held()) {
			press.move(event.y());
			return true;
		}
		return scrolling.drag(event.y(), view()) || super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		scrolling.release();
		switch (press.release()) {
			case RowPress.None _ -> {
				return super.mouseReleased(event);
			}
			case RowPress.Click(int index, boolean doubleClick) -> {
				if (stillDraggable(index) && row(index).click(doubleClick)) {
					playDownSound(minecraft.getSoundManager());
				}
			}
			case RowPress.Drop(int index) -> drop(index, event);
		}
		return true;
	}

	/** Whether row {@code index} still exists and still drags, after a press on it. */
	private boolean stillDraggable(int index) {
		return index < rowCount() && row(index).draggable();
	}

	/** Row {@code from} released after a drag: moved to the gap under the mouse, unless that leaves it in place. */
	private void drop(int from, MouseButtonEvent event) {
		int[] range = dropRange();
		if (range == null || !stillDraggable(from) || !view().contains(event.x(), event.y())) {
			return;
		}
		int gap = gapAt(event.y(), range);
		if (RowDrag.moves(from, gap)) {
			onMove(from, gap);
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return scrolling.wheel(scrollY, view());
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		Font font = minecraft.font;
		RowPainter.drawPanel(graphics, getX(), getY(), width, height);
		int count = rowCount();
		if (count == 0) {
			drawEmpty(graphics, font);
			return;
		}
		ListScrolling.View view = view();
		scrolling.clamp(view);
		int[] range = dropRange();
		forgetStaleDrag(range);
		boolean dragging = press.dragging();
		if (dragging) {
			scrolling.autoScroll(mouseY, view);
		}
		RowPainter.Frame frame = new RowPainter.Frame(graphics, font, new RowPainter.Area(getX() + PAD, rowRight(),
				innerTop(), innerTop() + innerHeight()), mouseX, mouseY);
		RowPainter.Rows rows = new RowPainter.Rows(this::row, count,
				isHovered() && !dragging ? rowAt(mouseX, mouseY) : -1, press.dragged());
		graphics.enableScissor(getX() + 1, innerTop(), getX() + width - 1, innerTop() + innerHeight());
		painter.drawRows(frame, rows, scrolling.offset());
		if (dragging && range != null) {
			painter.drawDropLine(frame, gapAt(mouseY, range), scrolling.offset());
		}
		graphics.disableScissor();
		scrolling.draw(graphics, view, isHovered(), mouseX, mouseY);
	}

	/** Drops a press whose row is gone or no longer draggable, or in a list that stopped reordering. */
	private void forgetStaleDrag(int @Nullable [] range) {
		if (press.held() && (range == null || !stillDraggable(press.row()))) {
			cancelDrag();
		}
	}

	/** The gap nearest to {@code mouseY}, within {@code range}. */
	private int gapAt(double mouseY, int[] range) {
		return RowDrag.gap(mouseY - innerTop() + scrolling.offset(), rowH, range[0], range[1]);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
