package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.core.sockets.SocketReport;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * A screen that can open one {@link Popup} over itself. While the popup is open it gets all the input, nothing
 * underneath is hovered, and Escape closes the popup only.
 */
public abstract class PopupScreen extends Screen {
	private @Nullable Popup popup;

	/**
	 * A screen titled {@code title}.
	 *
	 * @param title the title
	 */
	protected PopupScreen(Component title) {
		super(title);
	}

	/**
	 * Opens {@code opened} over the screen, closing the popup already open.
	 *
	 * @param opened the popup
	 */
	protected final void openPopup(Popup opened) {
		closePopup();
		clearFocus();
		popup = opened;
		opened.layout(width, height);
	}

	/** Closes the open popup, if any, back to the screen, which no press holds any more. */
	public final void closePopup() {
		if (popup != null) {
			popup.close();
			popup = null;
			// The click that opened the popup left the screen dragging, and its release went to the popup.
			setDragging(false);
		}
	}

	/**
	 * Whether a popup is open.
	 *
	 * @return true while a popup is open
	 */
	protected final boolean popupOpen() {
		return popup != null;
	}

	/**
	 * Hands the server's reports to the sockets popup, if it is open on that block.
	 *
	 * @param pos the block
	 * @param blocks the sockets of each block of its device
	 */
	public final void sockets(BlockPos pos, List<SocketReport> blocks) {
		if (popup instanceof SocketsPopup sockets) {
			sockets.show(pos, blocks);
		}
	}

	@Override
	protected void repositionElements() {
		super.repositionElements();
		if (popup != null) {
			popup.layout(width, height);
		}
	}

	@Override
	public void tick() {
		if (popup != null) {
			popup.tick();
		}
	}

	@Override
	public void removed() {
		super.removed();
		closePopup();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (popup == null) {
			return super.keyPressed(event);
		}
		if (event.isEscape()) {
			closePopup();
		} else {
			popup.keyPressed(event);
		}
		return true;
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		if (popup == null) {
			return super.keyReleased(event);
		}
		popup.keyReleased(event);
		return true;
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		return popup != null || super.charTyped(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (popup == null) {
			return super.mouseClicked(event, doubleClick);
		}
		popup.mouseClicked(event, doubleClick);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (popup == null) {
			return super.mouseReleased(event);
		}
		popup.mouseReleased(event);
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (popup == null) {
			return super.mouseDragged(event, dx, dy);
		}
		popup.mouseDragged(event, dx, dy);
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (popup == null) {
			return super.mouseScrolled(x, y, scrollX, scrollY);
		}
		popup.mouseScrolled(x, y, scrollX, scrollY);
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		// Under the popup, nothing is hovered.
		boolean open = popup != null;
		super.extractRenderState(graphics, open ? -1 : mouseX, open ? -1 : mouseY, a);
		if (popup != null) {
			popup.extract(graphics, mouseX, mouseY, a);
		}
	}
}
