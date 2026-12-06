package com.ravecraft.mod.client.screen.widget;

import java.util.List;
import java.util.Optional;
import java.util.function.IntFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/**
 * Draws the visible rows of a {@link RowList} for one frame: the highlight of the row under the mouse, each row, the
 * dimming of the row being dragged, its tooltip and the insertion line of a drag.
 */
final class RowPainter {
	private static final int DIMMED = 0x60000000;
	private static final int DROP_LINE = 0xFF000000 | SpeakerSprites.CURRENT;

	private final int rowH;

	/**
	 * A painter of rows {@code rowH} high.
	 *
	 * @param rowH the row height
	 */
	RowPainter(int rowH) {
		this.rowH = rowH;
	}

	/**
	 * What drawing the rows of one frame needs: where they run, and where the mouse is.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param area the box the rows are drawn in
	 * @param mouseX the mouse's x
	 * @param mouseY the mouse's y
	 */
	record Frame(GuiGraphicsExtractor graphics, Font font, Area area, int mouseX, int mouseY) {
	}

	/**
	 * The box rows are drawn in.
	 *
	 * @param left the rows' left edge
	 * @param right the rows' right edge
	 * @param top the top of the first row's place
	 * @param bottom the bottom of the visible rows
	 */
	record Area(int left, int right, int top, int bottom) {
	}

	/**
	 * The rows of the list, and which of them stand out.
	 *
	 * @param row row {@code i}
	 * @param count how many rows there are
	 * @param hovered the row under the mouse, or -1
	 * @param dragged the row being dragged, or -1
	 */
	record Rows(IntFunction<ListRow> row, int count, int hovered, int dragged) {
	}

	/**
	 * Draws the recessed panel behind the rows.
	 *
	 * @param graphics where to draw
	 * @param x the list's left edge
	 * @param y the list's top edge
	 * @param width the list's width
	 * @param height the list's height
	 */
	static void drawPanel(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SpeakerSprites.INSET, x, y, width, height);
	}

	/**
	 * Draws the rows visible at scroll {@code offset}.
	 *
	 * @param frame the frame being drawn
	 * @param rows the rows
	 * @param offset the scroll offset
	 */
	void drawRows(Frame frame, Rows rows, int offset) {
		for (int i = offset / rowH; i < rows.count(); i++) {
			int rowY = frame.area().top() + i * rowH - offset;
			if (rowY >= frame.area().bottom()) {
				break;
			}
			drawRow(frame, rows, i, rowY);
		}
	}

	/** Draws row {@code i} at {@code rowY}: its highlight, the row, the dimming of a dragged row and its tooltip. */
	private void drawRow(Frame frame, Rows rows, int i, int rowY) {
		GuiGraphicsExtractor graphics = frame.graphics();
		Area area = frame.area();
		ListRow row = rows.row().apply(i);
		boolean over = i == rows.hovered();
		if (over && row.highlights()) {
			graphics.fill(area.left(), rowY, area.right(), rowY + rowH, RowList.HOVER);
		}
		row.render(graphics, frame.font(), new ListRow.Box(area.left(), area.right(), rowY, rowH), over, frame.mouseX());
		if (i == rows.dragged()) {
			graphics.fill(area.left(), rowY, area.right(), rowY + rowH, DIMMED);
		}
		if (over) {
			showTooltip(frame, row);
		}
	}

	private static void showTooltip(Frame frame, ListRow row) {
		List<Component> tooltip = row.tooltipAt(frame.font(), frame.mouseX(), frame.area().right());
		if (!tooltip.isEmpty()) {
			frame.graphics().setTooltipForNextFrame(frame.font(), tooltip, Optional.empty(), frame.mouseX(),
					frame.mouseY());
		}
	}

	/**
	 * Draws the insertion line at {@code gap}, kept inside the visible rows.
	 *
	 * @param frame the frame being drawn
	 * @param gap the gap under the mouse
	 * @param offset the scroll offset
	 */
	void drawDropLine(Frame frame, int gap, int offset) {
		Area area = frame.area();
		int lineY = Math.clamp(area.top() + gap * rowH - offset, area.top(), area.bottom() - 1);
		frame.graphics().fill(area.left(), lineY, area.right(), lineY + 1, DROP_LINE);
	}
}
