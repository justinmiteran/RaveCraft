package com.ravecraft.mod.client.screen;

import static com.ravecraft.mod.client.screen.DigitalLayout.BANK_SHOWN;
import static com.ravecraft.mod.client.screen.DigitalLayout.BANK_X;
import static com.ravecraft.mod.client.screen.DigitalLayout.WINDOW_H;
import static com.ravecraft.mod.client.screen.DigitalLayout.WINDOW_W;
import static com.ravecraft.mod.client.screen.MixerLayout.MASTER_W;
import static com.ravecraft.mod.client.screen.MixerLayout.STRIP_W;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.client.audio.render.PflSelection;
import com.ravecraft.mod.client.screen.widget.AmpPanel;
import com.ravecraft.mod.client.screen.widget.HorizontalBar;
import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.core.mixer.TableStrip;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * A digital mixer table's screen. At the top, the layers and a dark screen with a page of the
 * chosen strip, or the table's scenes; at the bottom, the strips of the layer and the Master. Pressing a
 * strip chooses it. The dark screen folds away, to give its height to the faders.
 */
public class DigitalScreen extends TableScreen {
	private static final int GROUND = 0xFF141418;
	private static final int EDGE = 0xFF000000;
	private static final int INNER = 0xFF46464E;

	private final StripSelection selection = new StripSelection();
	/** The page the screen shows, null while it is folded. */
	private @Nullable DigitalPage panel;

	/**
	 * The screen of the table the digital mixer block at {@code pos} belongs to.
	 *
	 * @param pos a block of the table
	 * @param title the title
	 * @param meters the client's mixer meters
	 * @param pfl the voies listened to in the headphones, cleared when the screen closes
	 */
	public DigitalScreen(BlockPos pos, Component title, MixerMeters meters, PflSelection pfl) {
		super(pos, title, meters, pfl);
	}

	@Override
	int leastWidth() {
		return WINDOW_W;
	}

	@Override
	int leastHeight() {
		return WINDOW_H;
	}

	@Override
	Frame place() {
		selection.settle(table());
		return new Frame(Math.max(0, (width - WINDOW_W) / 2), Math.max(0, (height - WINDOW_H) / 2), WINDOW_W, WINDOW_H);
	}

	private int strips() {
		return selection.strips(table());
	}

	private int shown() {
		return Math.min(BANK_SHOWN, strips());
	}

	@Override
	int hidden() {
		return strips() - shown();
	}

	private Place strip(int shownIndex) {
		return new Place(frame().x() + BANK_X + shownIndex * MixerLayout.PITCH, frame().y() + bankY(),
				DigitalLayout.bankH(selection.folded(), hidden() > 0));
	}

	private int bankY() {
		return DigitalLayout.bankY(selection.folded());
	}

	private Place master() {
		return new Place(frame().x() + DigitalLayout.MASTER_X, frame().y() + bankY(),
				DigitalLayout.masterH(selection.folded()));
	}

	@Override
	int titleRoom() {
		return DigitalLayout.TITLE_W;
	}

	private int screenX() {
		return frame().x() + DigitalLayout.SCREEN_X;
	}

	private int screenY() {
		return frame().y() + DigitalLayout.SCREEN_Y;
	}

	@Override
	void addControls() {
		addTabs();
		panel = selection.folded() ? null : selection.panel(table(), meters(), this::rebuildWidgets);
		if (panel != null) {
			panel.add(this::addRenderableWidget, screenX(), screenY());
		}
		for (int i = 0; i < shown(); i++) {
			addStrip(selection.at(table(), scroll() + i), strip(i));
		}
		addStrip(TableStrip.MASTER, master());
	}

	/** A name being typed keeps the keys when the controls are made again. */
	@Override
	protected void setInitialFocus() {
		if (panel == null || panel.focus() == null) {
			super.setInitialFocus();
		} else {
			setInitialFocus(panel.focus());
		}
	}

	private void addStrip(TableStrip strip, Place at) {
		switch (strip.kind()) {
			case VOIE -> BankStrip.add(this::addRenderableWidget, table(), pfl(), strip.index(), at);
			case AUX -> BusStrip.addAux(this::addRenderableWidget, table(), strip.index(), at);
			case DCA -> BusStrip.addDca(this::addRenderableWidget, table(), strip.index(), at);
			case EFFECT -> EffectStrip.add(this::addRenderableWidget, table(), strip.index(), at);
			case MATRIX -> BusStrip.addMatrix(this::addRenderableWidget, table(), strip.index(), at);
			case MASTER -> BusStrip.addMaster(this::addRenderableWidget, table(), at);
		}
	}

	/** Adds the layers at the top, then the head of the screen. */
	private void addTabs() {
		for (StripSelection.Layer each : StripSelection.Layer.values()) {
			MixerToggle.Look look = new MixerToggle.Look(each.text(), each.text(), VoieStrip.COPPER, in -> each.tip());
			MixerToggle tab = new MixerToggle(frame().x() + DigitalLayout.LAYER_X + each.ordinal() * DigitalLayout.LAYER_PITCH,
					frame().y() + DigitalLayout.LAYER_Y, DigitalLayout.LAYER_W, look, selection.lit(each), in -> {
						open(each);
						rebuildWidgets();
					});
			tab.setHeight(DigitalLayout.LAYER_H);
			addRenderableWidget(tab);
		}
		ScreenHead.add(this::addRenderableWidget, selection, screenX(), screenY(), this::rebuildWidgets);
	}

	private void open(StripSelection.Layer layer) {
		selection.open(layer);
		scrollTo(selection.strip().place(table().auxes()) - BANK_SHOWN / 2);
	}

	/**
	 * Pressing a strip chooses it; the control under the mouse works on the same press, unless the choice folded the
	 * screen: the strips moved, and the press would land elsewhere on a fader.
	 */
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (!popupOpen() && table() != null && choose(stripAt(event.x(), event.y()))) {
			return true;
		}
		boolean used = super.mouseClicked(event, doubleClick);
		// the press of a button that made the controls again leaves the focus on that button, now gone: give it to the name
		if (panel != null && panel.focus() != null && getFocused() != null && !children().contains(getFocused())) {
			setFocused(panel.focus());
		}
		return used || panel != null && panel.click(event.x() - screenX(), event.y() - screenY());
	}

	/** Chooses a strip; true when that folded the screen. */
	private boolean choose(TableStrip pressed) {
		if (pressed.equals(selection.strip())) {
			return false;
		}
		boolean folded = selection.folded();
		selection.choose(table(), pressed);
		rebuildWidgets();
		return folded != selection.folded();
	}

	/** The strip there, or the chosen one when none is. */
	private TableStrip stripAt(double x, double y) {
		if (inside(master(), MASTER_W, x, y)) {
			return TableStrip.MASTER;
		}
		for (int i = 0; i < shown(); i++) {
			if (inside(strip(i), STRIP_W, x, y)) {
				return selection.at(table(), scroll() + i);
			}
		}
		return selection.strip();
	}

	private static boolean inside(Place at, int w, double x, double y) {
		return x >= at.x() && x < at.x() + w && y >= at.y() && y < at.y() + at.h();
	}

	@Override
	void back(GuiGraphicsExtractor graphics) {
		boolean wheels = panel != null && panel.wheels();
		int x = screenX();
		int y = screenY();
		int open = wheels ? DigitalLayout.SCREEN_H : DigitalLayout.SCREEN_TALL;
		int h = panel == null ? DigitalLayout.SCREEN_FOLDED : open;
		graphics.fill(x, y, x + DigitalLayout.SCREEN_W, y + h, EDGE);
		graphics.fill(x + 1, y + 1, x + DigitalLayout.SCREEN_W - 1, y + h - 1, INNER);
		graphics.fill(x + 2, y + 2, x + DigitalLayout.SCREEN_W - 2, y + h - 2, GROUND);
		if (wheels) {
			AmpPanel.recessed(graphics, x, y + DigitalLayout.WHEELS_Y, DigitalLayout.SCREEN_W, DigitalLayout.WHEELS_H);
		}
	}

	@Override
	void front(GuiGraphicsExtractor graphics) {
		ScreenHead.draw(graphics, font, table(), selection, screenX(), screenY());
		if (panel != null) {
			panel.draw(graphics, font, screenX(), screenY());
		}
		for (int i = 0; i < shown(); i++) {
			drawStrip(graphics, selection.at(table(), scroll() + i), strip(i));
		}
		drawStrip(graphics, TableStrip.MASTER, master());
		HorizontalBar.draw(graphics, frame().x() + BANK_X, frame().y() + DigitalLayout.BAR_Y, DigitalLayout.BANK_W,
				new HorizontalBar.Columns(strips(), shown(), scroll()));
	}

	/** Draws a strip, framed when it is the one whose page shows. */
	private void drawStrip(GuiGraphicsExtractor graphics, TableStrip strip, Place at) {
		drawContents(graphics, strip, at);
		if (!selection.wholeTable() && strip.equals(selection.strip())) {
			BankStrip.frame(graphics, at, strip.equals(TableStrip.MASTER) ? MASTER_W : STRIP_W);
		}
	}

	/** Draws what a strip shows, by its kind. */
	private void drawContents(GuiGraphicsExtractor graphics, TableStrip strip, Place at) {
		switch (strip.kind()) {
			case VOIE -> BankStrip.draw(graphics, font, table(), meters(), strip.index(), at);
			case AUX -> BusStrip.aux(graphics, font, table(), meters(), strip.index(), at);
			case DCA -> BusStrip.dca(graphics, font, table(), strip.index(), at);
			case EFFECT -> EffectStrip.draw(graphics, font, table(), strip.index(), at);
			case MATRIX -> BusStrip.matrix(graphics, font, table(), meters(), strip.index(), at);
			case MASTER -> {
				BusStrip.masterPanel(graphics, at);
				BusStrip.master(graphics, font, table(), meters(), at);
			}
		}
	}
}
