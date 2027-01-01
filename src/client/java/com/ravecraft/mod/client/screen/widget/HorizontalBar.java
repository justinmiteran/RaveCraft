package com.ravecraft.mod.client.screen.widget;

import com.ravecraft.mod.core.ui.ColumnBar;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.CommonComponents;
import org.jspecify.annotations.Nullable;

/**
 * The thin bar under columns that do not all fit: it shows which ones are on screen, and the mouse drags it (see
 * {@link ColumnBar}). One bar lives as long as its window, so that a drag goes on while the window is made again.
 */
public final class HorizontalBar extends AbstractWidget {
	public static final int HEIGHT = 3;
	/** How far above and below the bar a press still grabs it: the bar alone is too thin to aim at. */
	private static final int REACH = 2;
	private static final int TRACK = 0xFF2A2A30;
	private static final int THUMB = 0xFFAFAFB6;

	private final ColumnBar held = new ColumnBar();
	private final IntConsumer onScroll;
	private ColumnBar.View view = new ColumnBar.View(0, 0, 1, 1, 0);

	/**
	 * A bar, hidden until it is placed.
	 *
	 * @param onScroll gets the first column to show
	 */
	public HorizontalBar(IntConsumer onScroll) {
		super(0, 0, 0, HEIGHT + 2 * REACH, CommonComponents.EMPTY);
		this.onScroll = onScroll;
		visible = false;
	}

	/**
	 * Places the bar, hidden when every column is on screen.
	 *
	 * @param y the bar's top
	 * @param placed the bar and its columns
	 */
	public void place(int y, ColumnBar.View placed) {
		view = placed;
		setRectangle(view.w(), HEIGHT + 2 * REACH, view.x(), y - REACH);
		visible = view.scrolls();
	}

	/**
	 * Whether the mouse holds the thumb.
	 *
	 * @return true while dragging
	 */
	public boolean dragging() {
		return held.dragging();
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		onScroll.accept(held.press(event.x(), view));
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dx, double dy) {
		if (held.dragging()) {
			onScroll.accept(held.drag(event.x(), view));
		}
	}

	@Override
	public void onRelease(MouseButtonEvent event) {
		held.release();
	}

	@Override
	public void playDownSound(SoundManager soundManager) {
	}

	/** Only the mouse uses the bar: Tab passes over it. */
	@Override
	public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
		return null;
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		int y = getY() + REACH;
		graphics.fill(view.x(), y, view.x() + view.w(), y + HEIGHT, TRACK);
		graphics.fill(view.thumbX(), y, view.thumbX() + view.thumbW(), y + HEIGHT, THUMB);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}
}
